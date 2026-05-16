package com.shopmcp.payment.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.export")
public record ExportProperties(@Positive int maxRows, @Positive int pageSize) {

    public int maxPages() {
        return (maxRows + pageSize - 1) / pageSize;
    }
}
