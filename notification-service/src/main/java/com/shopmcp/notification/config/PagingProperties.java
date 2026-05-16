package com.shopmcp.notification.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.paging")
public record PagingProperties(@Positive int defaultSize, @Positive int maxSize) {
}
