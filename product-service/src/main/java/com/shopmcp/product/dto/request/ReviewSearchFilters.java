package com.shopmcp.product.dto.request;

import com.shopmcp.product.entity.ReviewStatus;
import com.shopmcp.product.validation.ProductConstraints;
import com.shopmcp.product.web.EnumSelection;
import com.shopmcp.product.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.hibernate.validator.constraints.UUID;

public record ReviewSearchFilters(
        @Schema(format = "uuid") @UUID String vendorId,
        @Schema(format = "uuid") @UUID String productId,
        List<@NotNull ReviewStatus> status,
        @Min(ProductConstraints.RATING_MIN) @Max(ProductConstraints.RATING_MAX) Integer rating) {

    public static final ReviewSearchFilters NONE = new ReviewSearchFilters(null, null, null, null);

    public ReviewSearchFilters {
        vendorId = TextFilter.of(vendorId);
        productId = TextFilter.of(productId);
        status = EnumSelection.of(status);
    }
}
