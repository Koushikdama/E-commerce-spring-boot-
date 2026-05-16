package com.shopmcp.order.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.invoice")
public record InvoiceProperties(@NotBlank String sellerName, @NotBlank String sellerAddress, String sellerTaxId,
                                @NotBlank String taxName,
                                @NotNull @PositiveOrZero @DecimalMax("100") BigDecimal taxPercent,
                                @NotNull ZoneId zone) {

    public boolean hasTax() {
        return taxPercent.signum() > 0;
    }
}
