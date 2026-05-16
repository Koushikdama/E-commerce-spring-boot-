package com.shopmcp.inventory.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.inventory.bulk")
public record BulkProperties(@Positive int maxItems, @Positive int concurrency) {
}
