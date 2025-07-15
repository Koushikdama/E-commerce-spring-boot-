package com.shopmcp.order.dto.request;

import com.shopmcp.order.validation.RequestPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

public record PayoutSearchFilters(
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId) {

    public static final PayoutSearchFilters NONE = new PayoutSearchFilters(null);
}
