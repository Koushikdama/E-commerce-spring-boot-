package com.shopmcp.product.dto.request;

import com.shopmcp.product.validation.ProductConstraints;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ProductReviewFilters(
        @Min(ProductConstraints.RATING_MIN) @Max(ProductConstraints.RATING_MAX) Integer rating) {

    public static final ProductReviewFilters NONE = new ProductReviewFilters(null);
}
