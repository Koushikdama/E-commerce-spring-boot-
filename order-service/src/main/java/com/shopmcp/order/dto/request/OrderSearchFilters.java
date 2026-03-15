package com.shopmcp.order.dto.request;

import com.shopmcp.order.entity.OrderStatus;
import com.shopmcp.order.validation.RequestPatterns;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;

public record OrderSearchFilters(
        List<@NotNull OrderStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String userId,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId,
        Instant createdFrom,
        Instant createdTo) {

    public static final OrderSearchFilters NONE = new OrderSearchFilters(null, null, null, null, null);

    public OrderSearchFilters {
        userId = TextFilter.of(userId);
        vendorId = TextFilter.of(vendorId);
        status = EnumSelection.of(status);
    }
}
