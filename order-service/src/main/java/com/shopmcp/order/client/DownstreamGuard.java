package com.shopmcp.order.client;

import com.shopmcp.order.config.ResilienceProperties;
import com.shopmcp.order.exception.DownstreamTimeoutException;
import com.shopmcp.order.exception.DownstreamUnavailableException;
import com.shopmcp.order.exception.ShopException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public class DownstreamGuard {

    private final ResilienceProperties properties;
    private final CircuitBreakerRegistry registry;

    public DownstreamGuard(ResilienceProperties properties) {
        ResilienceProperties.CircuitBreaker breaker = properties.circuitBreaker();
        this.properties = properties;
        this.registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .failureRateThreshold(breaker.failureRateThreshold())
                .slidingWindowSize(breaker.slidingWindowSize())
                .minimumNumberOfCalls(breaker.slidingWindowSize())
                .waitDurationInOpenState(breaker.openStateDuration())
                .recordException(RetryPolicy::isTransient)
                .build());
    }

    public ResilienceProperties.Retry retry() {
        return properties.retry();
    }

    public Duration defaultTimeout() {
        return properties.defaultTimeout();
    }

    public <T> Mono<T> read(String service, Mono<T> call) {
        return read(service, call, properties.defaultTimeout());
    }

    public <T> Mono<T> read(String service, Mono<T> call, Duration timeout) {
        return call.timeout(timeout)
                .retryWhen(RetryPolicy.transientRetry(properties.retry()))
                .transformDeferred(CircuitBreakerOperator.of(breaker(service)))
                .onErrorMap(error -> translate(service, error));
    }

    public <T> Flux<T> readMany(String service, Flux<T> call) {
        return readMany(service, call, properties.defaultTimeout());
    }

    public <T> Flux<T> readMany(String service, Flux<T> call, Duration timeout) {
        return call.timeout(timeout)
                .retryWhen(RetryPolicy.transientRetry(properties.retry()))
                .transformDeferred(CircuitBreakerOperator.of(breaker(service)))
                .onErrorMap(error -> translate(service, error));
    }

    public <T> Mono<T> idempotentWrite(String service, Mono<T> call, Duration timeout) {
        return read(service, call, timeout);
    }

    public <T> Mono<T> write(String service, Mono<T> call) {
        return write(service, call, properties.defaultTimeout());
    }

    public <T> Mono<T> write(String service, Mono<T> call, Duration timeout) {
        return call.timeout(timeout)
                .transformDeferred(CircuitBreakerOperator.of(breaker(service)))
                .onErrorMap(error -> translate(service, error));
    }

    private CircuitBreaker breaker(String service) {
        return registry.circuitBreaker(service);
    }

    static Throwable translate(String service, Throwable error) {
        return switch (error) {
            case ShopException shop -> shop;
            case TimeoutException timeout -> new DownstreamTimeoutException(service, timeout);
            case CallNotPermittedException open -> new DownstreamUnavailableException(service, open);
            case WebClientResponseException response when response.getStatusCode().is5xxServerError() ->
                    new DownstreamUnavailableException(service, response);
            default -> RetryPolicy.isTransient(error) ? new DownstreamUnavailableException(service, error) : error;
        };
    }
}
