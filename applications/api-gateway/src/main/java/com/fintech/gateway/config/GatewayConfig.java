package com.fintech.gateway.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Objects;

@Slf4j
@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
            // Auth Service Routes
            .route("auth-service", r -> r
                .path("/api/v1/auth/**", "/oauth2/**", "/login/**")
                .filters(f -> f
                    .circuitBreaker(config -> config
                        .setName("authCircuitBreaker")
                        .setFallbackUri("forward:/fallback/auth"))
                    .retry(retryConfig -> retryConfig
                        .setRetries(3)
                        .setStatuses(HttpStatus.SERVICE_UNAVAILABLE))
                    .requestRateLimiter(rateLimiter -> rateLimiter
                        .setRateLimiter(redisRateLimiter())
                        .setKeyResolver(userKeyResolver()))
                    .stripPrefix(0))
                .uri("lb://auth-service"))
            
            // Payment Service Routes - STRICT RATE LIMITING
            .route("payment-service", r -> r
                .path("/api/v1/payments/**", "/api/v1/transactions/**")
                .filters(f -> f
                    .circuitBreaker(config -> config
                        .setName("paymentCircuitBreaker")
                        .setFallbackUri("forward:/fallback/payment"))
                    .requestRateLimiter(rateLimiter -> rateLimiter
                        .setRateLimiter(paymentRateLimiter())
                        .setKeyResolver(userKeyResolver()))
                    .stripPrefix(0))
                .uri("lb://payment-service"))
            
            // Order Service Routes
            .route("order-service", r -> r
                .path("/api/v1/orders/**", "/api/v1/cart/**")
                .filters(f -> f
                    .circuitBreaker(config -> config
                        .setName("orderCircuitBreaker")
                        .setFallbackUri("forward:/fallback/order"))
                    .requestRateLimiter(rateLimiter -> rateLimiter
                        .setRateLimiter(redisRateLimiter())
                        .setKeyResolver(userKeyResolver()))
                    .stripPrefix(0))
                .uri("lb://order-service"))
            
            // Notification Service - WebSocket Support
            .route("notification-service", r -> r
                .path("/api/v1/notifications/**", "/ws/**")
                .filters(f -> f
                    .circuitBreaker(config -> config
                        .setName("notificationCircuitBreaker")
                        .setFallbackUri("forward:/fallback/notification"))
                    .stripPrefix(0))
                .uri("lb://notification-service"))
            
            .build();
    }

    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> defaultCustomizer() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
            .circuitBreakerConfig(CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMillis(1000))
                .slidingWindowSize(10)
                .permittedNumberOfCallsInHalfOpenState(3)
                .slowCallRateThreshold(80)
                .slowCallDurationThreshold(Duration.ofSeconds(5))
                .build())
            .timeLimiterConfig(TimeLimiterConfig.custom()
                .timeoutDuration(Duration.ofSeconds(10))
                .build())
            .build());
    }

    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("X-User-Id"))
            .defaultIfEmpty(Objects.requireNonNull(exchange.getRequest().getRemoteAddress()).getAddress().getHostAddress());
    }

    @Bean
    public RedisRateLimiter redisRateLimiter() {
        return new RedisRateLimiter(100, 200, 1);
    }

    @Bean
    public RedisRateLimiter paymentRateLimiter() {
        // Stricter rate limiting for payment operations
        return new RedisRateLimiter(20, 50, 1);
    }
}
