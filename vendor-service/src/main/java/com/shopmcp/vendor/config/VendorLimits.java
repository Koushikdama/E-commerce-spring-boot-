package com.shopmcp.vendor.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.vendor.limits")
public record VendorLimits(@Positive int batchMax) {
}
