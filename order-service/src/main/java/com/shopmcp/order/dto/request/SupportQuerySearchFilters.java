package com.shopmcp.order.dto.request;

import com.shopmcp.order.entity.SupportQueryStatus;
import com.shopmcp.order.entity.SupportQueryType;
import com.shopmcp.order.validation.RequestPatterns;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record SupportQuerySearchFilters(
        List<@NotNull SupportQueryType> type,
        List<@NotNull SupportQueryStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String userId) {

    public static final SupportQuerySearchFilters NONE = new SupportQuerySearchFilters(null, null, null);

    public SupportQuerySearchFilters {
        userId = TextFilter.of(userId);
        type = EnumSelection.of(type);
        status = EnumSelection.of(status);
    }
}
