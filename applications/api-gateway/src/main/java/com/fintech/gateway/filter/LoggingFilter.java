package com.fintech.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Slf4j
@Component
public class LoggingFilter implements GlobalFilter, Ordered {

    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String REQUEST_START_TIME = "requestStartTime";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String correlationId = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID_HEADER);
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
        }
        
        final String finalCorrelationId = correlationId;
        exchange.getAttributes().put(REQUEST_START_TIME, System.currentTimeMillis());
        exchange.getAttributes().put(CORRELATION_ID_HEADER, finalCorrelationId);
        
        // Log incoming request
        log.info("[{}] {} {} - Query: {}",
            finalCorrelationId,
            exchange.getRequest().getMethod(),
            exchange.getRequest().getPath(),
            exchange.getRequest().getURI().getQuery());
        
        return chain.filter(exchange)
            .then(Mono.fromRunnable(() -> {
                Long startTime = exchange.getAttribute(REQUEST_START_TIME);
                long duration = startTime != null ? System.currentTimeMillis() - startTime : 0;
                
                log.info("[{}] Response: {} - Duration: {}ms",
                    finalCorrelationId,
                    exchange.getResponse().getStatusCode(),
                    duration);
            }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
