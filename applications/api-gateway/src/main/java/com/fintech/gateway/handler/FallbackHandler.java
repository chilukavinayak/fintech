package com.fintech.gateway.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/fallback")
public class FallbackHandler {

    @GetMapping("/auth")
    public ResponseEntity<Map<String, Object>> authFallback() {
        log.warn("Auth service fallback triggered");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                "error", "Authentication service unavailable",
                "message", "Please try again later",
                "timestamp", Instant.now().toString(),
                "service", "auth-service"
            ));
    }

    @GetMapping("/payment")
    public ResponseEntity<Map<String, Object>> paymentFallback() {
        log.error("Payment service fallback triggered");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                "error", "Payment processing temporarily unavailable",
                "message", "Your transaction is safe. Please retry in a few moments.",
                "timestamp", Instant.now().toString(),
                "service", "payment-service",
                "retryAfter", "30"
            ));
    }

    @GetMapping("/order")
    public ResponseEntity<Map<String, Object>> orderFallback() {
        log.warn("Order service fallback triggered");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                "error", "Order service unavailable",
                "message", "Unable to process orders at this time",
                "timestamp", Instant.now().toString(),
                "service", "order-service"
            ));
    }

    @GetMapping("/notification")
    public ResponseEntity<Map<String, Object>> notificationFallback() {
        log.warn("Notification service fallback triggered");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                "error", "Notification service unavailable",
                "message", "Real-time notifications are delayed",
                "timestamp", Instant.now().toString(),
                "service", "notification-service"
            ));
    }
}
