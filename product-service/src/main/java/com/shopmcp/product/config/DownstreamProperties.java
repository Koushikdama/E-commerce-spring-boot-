package com.shopmcp.product.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.downstream")
public record DownstreamProperties(@NotNull Duration inventoryCreateTimeout, @NotNull Duration defaultTimeout,
                                   @NotNull Duration responseMargin) {

    public Duration inventoryResponseTimeout() {
        return inventoryCreateTimeout.plus(responseMargin);
    }

    public Duration defaultResponseTimeout() {
        return defaultTimeout.plus(responseMargin);
    }
}
