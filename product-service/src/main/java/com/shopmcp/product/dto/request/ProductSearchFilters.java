package com.shopmcp.product.dto.request;

import com.shopmcp.product.entity.ProductStatus;
import com.shopmcp.product.validation.ProductConstraints;
import com.shopmcp.product.validation.ValidPriceRange;
import com.shopmcp.product.web.EnumSelection;
import com.shopmcp.product.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.hibernate.validator.constraints.UUID;

@ValidPriceRange
public record ProductSearchFilters(
        SearchScope scope,
        @Size(min = ProductConstraints.QUERY_MIN, max = ProductConstraints.QUERY_MAX) String phrase,
        List<@NotNull ProductStatus> status,
        @Schema(format = "uuid") @UUID String categoryId,
        @Schema(format = "uuid") @UUID String vendorId,
        @DecimalMin(ProductConstraints.MIN_FILTER_PRICE)
        @Digits(integer = ProductConstraints.FILTER_PRICE_INTEGER_DIGITS,
                fraction = ProductConstraints.PRICE_FRACTION_DIGITS)
        BigDecimal minPrice,
        @DecimalMin(ProductConstraints.MIN_FILTER_PRICE)
        @Digits(integer = ProductConstraints.FILTER_PRICE_INTEGER_DIGITS,
                fraction = ProductConstraints.PRICE_FRACTION_DIGITS)
        BigDecimal maxPrice,
        Instant createdFrom,
        Instant createdTo) implements PriceRange {

    public static final ProductSearchFilters NONE =
            new ProductSearchFilters(null, null, null, null, null, null, null, null, null);

    public ProductSearchFilters {
        phrase = TextFilter.of(phrase);
        categoryId = TextFilter.of(categoryId);
        vendorId = TextFilter.of(vendorId);
        scope = scope == null ? SearchScope.CATALOG : scope;
        status = EnumSelection.of(status);
    }

    public boolean hasPriceRange() {
        return minPrice != null || maxPrice != null;
    }

    public boolean hasDateRange() {
        return createdFrom != null || createdTo != null;
    }
}
