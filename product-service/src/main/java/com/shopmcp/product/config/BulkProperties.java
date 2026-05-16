package com.shopmcp.product.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.product.bulk")
public record BulkProperties(@Positive int maxItems, @Positive int concurrency) {
}
