package com.shopmcp.inventory.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.export")
public record ExportProperties(@Positive int maxRows, @Positive @Max(100) int pageSize) {

    public int maxPages() {
        return (maxRows + pageSize - 1) / pageSize;
    }
}
