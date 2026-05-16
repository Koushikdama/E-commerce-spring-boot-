package com.shopmcp.notification.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.resilience")
public record ResilienceProperties(@NotNull @Valid Retry retry, @NotNull @Valid CircuitBreaker circuitBreaker,
                                   @NotNull Duration defaultTimeout, @NotNull Duration connectTimeout,
                                   @NotNull Duration responseTimeout, @NotNull Duration retryAfter) {

    public record Retry(@PositiveOrZero int maxRetries, @NotNull Duration firstBackoff) {
    }

    public record CircuitBreaker(@Positive @Max(100) float failureRateThreshold, @Positive int slidingWindowSize,
                                 @NotNull Duration openStateDuration) {
    }
}
