package com.shopmcp.order.dto.request;

import com.shopmcp.order.entity.ReturnStatus;
import com.shopmcp.order.service.ReturnScope;
import com.shopmcp.order.validation.RequestPatterns;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record ReturnSearchFilters(
        ReturnScope scope,
        List<@NotNull ReturnStatus> status,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId) {

    public static final ReturnSearchFilters NONE = new ReturnSearchFilters(null, null, null);

    public ReturnSearchFilters {
        vendorId = TextFilter.of(vendorId);
        scope = scope == null ? ReturnScope.MINE : scope;
        status = EnumSelection.of(status);
    }
}
