package com.shopmcp.order.dto.request;

import com.shopmcp.order.entity.FulfilmentStatus;
import com.shopmcp.order.validation.RequestPatterns;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;

public record FulfilmentSearchFilters(
        List<@NotNull FulfilmentStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String orderId,
        Instant placedFrom,
        Instant placedTo) {

    public static final FulfilmentSearchFilters NONE = new FulfilmentSearchFilters(null, null, null, null, null);

    public FulfilmentSearchFilters {
        vendorId = TextFilter.of(vendorId);
        orderId = TextFilter.of(orderId);
        status = EnumSelection.of(status);
    }
}
