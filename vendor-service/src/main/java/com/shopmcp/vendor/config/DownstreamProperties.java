package com.shopmcp.vendor.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.downstream")
public record DownstreamProperties(@NotNull Duration timeout, @NotNull Duration responseMargin,
                                   @NotBlank String vendorRole) {

    public Duration responseTimeout() {
        return timeout.plus(responseMargin);
    }
}
