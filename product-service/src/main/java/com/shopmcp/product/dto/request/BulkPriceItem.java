package com.shopmcp.product.dto.request;

import com.shopmcp.product.validation.ProductConstraints;
import com.shopmcp.product.validation.ValidPricing;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.hibernate.validator.constraints.UUID;

@ValidPricing
public record BulkPriceItem(
        @NotBlank @UUID String productId,
        @NotNull @DecimalMin(ProductConstraints.MIN_PRICE) @DecimalMax(ProductConstraints.MAX_PRICE)
        @Digits(integer = ProductConstraints.PRICE_INTEGER_DIGITS, fraction = ProductConstraints.PRICE_FRACTION_DIGITS)
        BigDecimal price,
        @DecimalMin(ProductConstraints.MIN_PRICE) @DecimalMax(ProductConstraints.MAX_PRICE)
        @Digits(integer = ProductConstraints.PRICE_INTEGER_DIGITS, fraction = ProductConstraints.PRICE_FRACTION_DIGITS)
        BigDecimal mrp) implements PricedRequest {
}
