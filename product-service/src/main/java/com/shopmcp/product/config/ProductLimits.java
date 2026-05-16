package com.shopmcp.product.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.product.limits")
public record ProductLimits(@Positive int batchMax, @Positive int maxInitialStock, @Positive int maxLowStockThreshold,
                            @Positive int maxAttributes) {
}
