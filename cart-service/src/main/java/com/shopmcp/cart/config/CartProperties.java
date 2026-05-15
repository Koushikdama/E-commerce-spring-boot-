package com.shopmcp.cart.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.cart")
public record CartProperties(@Positive int maxLines, @Positive int maxQuantityPerLine,
                             @NotNull Duration downstreamTimeout, @Positive int batchSize) {
}
