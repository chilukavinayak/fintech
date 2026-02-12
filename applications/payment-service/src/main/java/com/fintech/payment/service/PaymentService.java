package com.fintech.payment.service;

import com.fintech.payment.dto.PaymentRequest;
import com.fintech.payment.dto.PaymentResponse;
import com.fintech.payment.exception.PaymentException;
import com.fintech.payment.model.Payment;
import com.fintech.payment.repository.PaymentRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {
    
    private final PaymentRepository paymentRepository;
    private final StripePaymentProvider stripeProvider;
    private final RedissonClient redissonClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MeterRegistry meterRegistry;
    
    @Value("${payment.max-amount:100000}")
    private BigDecimal maxPaymentAmount;
    
    @Value("${payment.lock-timeout-seconds:30}")
    private int lockTimeoutSeconds;
    
    private static final String PAYMENT_TOPIC = "payment-events";
    private static final String IDEMPOTENCY_LOCK_PREFIX = "idempotency:";
    
    /**
     * Process a payment with idempotency, circuit breaker, and distributed locking
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    @CircuitBreaker(name = "payment", fallbackMethod = "processPaymentFallback")
    @Retry(name = "payment")
    @RateLimiter(name = "payment")
    public PaymentResponse processPayment(PaymentRequest request) {
        Timer.Sample sample = Timer.start(meterRegistry);
        
        try {
            // Validate request
            validatePaymentRequest(request);
            
            // Check idempotency - prevents duplicate payments
            Payment existingPayment = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey())
                .orElse(null);
            
            if (existingPayment != null) {
                log.info("Returning idempotent payment result: {}", existingPayment.getId());
                return mapToResponse(existingPayment);
            }
            
            // Acquire distributed lock for idempotency key
            String lockKey = IDEMPOTENCY_LOCK_PREFIX + request.getIdempotencyKey();
            RLock lock = redissonClient.getLock(lockKey);
            
            boolean locked = lock.tryLock(lockTimeoutSeconds, TimeUnit.SECONDS);
            if (!locked) {
                throw new PaymentException("Unable to acquire lock for payment processing. Please retry.");
            }
            
            try {
                // Double-check after acquiring lock
                existingPayment = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey())
                    .orElse(null);
                if (existingPayment != null) {
                    return mapToResponse(existingPayment);
                }
                
                // Create payment record
                Payment payment = createPaymentEntity(request);
                payment = paymentRepository.save(payment);
                
                // Process with provider (Stripe)
                Payment processedPayment = stripeProvider.processPayment(payment, request);
                
                // Update payment status
                processedPayment.setProcessedAt(Instant.now());
                processedPayment = paymentRepository.save(processedPayment);
                
                // Publish event for downstream processing
                publishPaymentEvent(processedPayment);
                
                // Record metrics
                recordPaymentMetrics(processedPayment);
                
                log.info("Payment processed successfully: {}", processedPayment.getId());
                
                return mapToResponse(processedPayment);
                
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
            
        } catch (Exception e) {
            log.error("Payment processing failed", e);
            Counter.builder("payment.failed")
                .tag("reason", e.getClass().getSimpleName())
                .register(meterRegistry)
                .increment();
            throw e;
        } finally {
            sample.stop(Timer.builder("payment.processing.duration")
                .description("Payment processing duration")
                .register(meterRegistry));
        }
    }
    
    /**
     * Refund a completed payment
     */
    @Transactional
    @CircuitBreaker(name = "refund")
    public PaymentResponse refundPayment(UUID paymentId, BigDecimal amount, String reason) {
        Payment payment = paymentRepository.findById(paymentId)
            .orElseThrow(() -> new PaymentException("Payment not found: " + paymentId));
        
        if (payment.getStatus() != Payment.PaymentStatus.COMPLETED) {
            throw new PaymentException("Cannot refund payment with status: " + payment.getStatus());
        }
        
        // Process refund via provider
        Payment refundedPayment = stripeProvider.refundPayment(payment, amount, reason);
        refundedPayment = paymentRepository.save(refundedPayment);
        
        // Publish refund event
        publishPaymentEvent(refundedPayment);
        
        log.info("Payment refunded: {}", paymentId);
        
        return mapToResponse(refundedPayment);
    }
    
    /**
     * Get payment by ID with caching
     */
    @org.springframework.cache.annotation.Cacheable(value = "payments", key = "#paymentId")
    public PaymentResponse getPayment(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
            .orElseThrow(() -> new PaymentException("Payment not found: " + paymentId));
        return mapToResponse(payment);
    }
    
    private void validatePaymentRequest(PaymentRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("Invalid payment amount");
        }
        
        if (request.getAmount().compareTo(maxPaymentAmount) > 0) {
            throw new PaymentException("Payment amount exceeds maximum allowed: " + maxPaymentAmount);
        }
        
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new PaymentException("Idempotency key is required");
        }
    }
    
    private Payment createPaymentEntity(PaymentRequest request) {
        return Payment.builder()
            .userId(request.getUserId())
            .idempotencyKey(request.getIdempotencyKey())
            .amount(request.getAmount())
            .currency(request.getCurrency())
            .status(Payment.PaymentStatus.PENDING)
            .method(request.getMethod())
            .description(request.getDescription())
            .metadata(request.getMetadata())
            .build();
    }
    
    private void publishPaymentEvent(Payment payment) {
        try {
            PaymentEvent event = PaymentEvent.builder()
                .paymentId(payment.getId())
                .userId(payment.getUserId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .status(payment.getStatus().name())
                .timestamp(Instant.now())
                .build();
            
            kafkaTemplate.send(PAYMENT_TOPIC, payment.getId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish payment event", ex);
                    }
                });
        } catch (Exception e) {
            log.error("Error publishing payment event", e);
            // Don't fail the transaction if event publishing fails
        }
    }
    
    private void recordPaymentMetrics(Payment payment) {
        Counter.builder("payment.processed")
            .tag("status", payment.getStatus().name())
            .tag("method", payment.getMethod().name())
            .tag("currency", payment.getCurrency())
            .register(meterRegistry)
            .increment();
        
        // Revenue tracking
        if (payment.getStatus() == Payment.PaymentStatus.COMPLETED) {
            meterRegistry.gauge("payment.revenue", 
                java.util.Collections.singletonList(io.micrometer.core.instrument.Tag.of("currency", payment.getCurrency())),
                payment.getAmount().doubleValue());
        }
    }
    
    private PaymentResponse mapToResponse(Payment payment) {
        return PaymentResponse.builder()
            .id(payment.getId())
            .userId(payment.getUserId())
            .amount(payment.getAmount())
            .currency(payment.getCurrency())
            .status(payment.getStatus())
            .method(payment.getMethod())
            .providerReference(payment.getProviderReference())
            .description(payment.getDescription())
            .createdAt(payment.getCreatedAt())
            .processedAt(payment.getProcessedAt())
            .build();
    }
    
    /**
     * Circuit breaker fallback method
     */
    private PaymentResponse processPaymentFallback(PaymentRequest request, Exception ex) {
        log.error("Payment processing fallback triggered", ex);
        throw new PaymentException("Payment service temporarily unavailable. Please retry shortly.");
    }
    
    @lombok.Data
    @lombok.Builder
    public static class PaymentEvent {
        private UUID paymentId;
        private UUID userId;
        private BigDecimal amount;
        private String currency;
        private String status;
        private Instant timestamp;
    }
}
