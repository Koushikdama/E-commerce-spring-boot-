package com.shopmcp.payment.dto.request;

import com.shopmcp.payment.entity.PaymentStatus;
import com.shopmcp.payment.validation.ValidationPatterns;
import com.shopmcp.payment.web.EnumSelection;
import com.shopmcp.payment.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;

public record PaymentSearchFilters(
        List<@NotNull PaymentStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = ValidationPatterns.UUID) String orderId,
        @Schema(format = "uuid") @Pattern(regexp = ValidationPatterns.UUID) String userId,
        Instant createdFrom,
        Instant createdTo) {

    public static final PaymentSearchFilters NONE = new PaymentSearchFilters(null, null, null, null, null);

    public PaymentSearchFilters {
        orderId = TextFilter.of(orderId);
        userId = TextFilter.of(userId);
        status = EnumSelection.of(status);
    }

    @AssertTrue(message = "createdFrom must be before createdTo")
    @Schema(hidden = true)
    public boolean isRangeValid() {
        return createdFrom == null || createdTo == null || createdFrom.isBefore(createdTo);
    }
}
