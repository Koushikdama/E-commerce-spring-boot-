package com.shopmcp.gateway.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.gateway.routes")
public record RouteProperties(@PositiveOrZero int getRetries, @NotNull Duration connectTimeout,
                              @NotNull Duration defaultTimeout, @NotNull Duration writeTimeout,
                              @NotNull Duration orderTimeout, @NotNull Duration imageTimeout,
                              @NotNull Duration longTimeout, @NotNull DataSize maxImageRequestSize,
                              @NotNull @Valid CircuitBreaker circuitBreaker) {

    public record CircuitBreaker(@Positive @Max(100) float failureRateThreshold, @Positive int slidingWindowSize,
                                 @NotNull Duration openStateDuration, @NotNull Duration timeLimit,
                                 @NotNull Duration longTimeLimit) {
    }
}
