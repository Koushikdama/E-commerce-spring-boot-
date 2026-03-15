package com.shopmcp.order.dto.request;

import com.shopmcp.order.entity.EarningStatus;
import com.shopmcp.order.validation.RequestPatterns;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record EarningSearchFilters(
        List<@NotNull EarningStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId) {

    public static final EarningSearchFilters NONE = new EarningSearchFilters(null, null);

    public EarningSearchFilters {
        vendorId = TextFilter.of(vendorId);
        status = EnumSelection.of(status);
    }
}
