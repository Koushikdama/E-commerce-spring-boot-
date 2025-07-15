package com.shopmcp.order.dto.request;

import com.shopmcp.order.validation.RequestPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record DashboardSearchFilters(
        @Size(max = 100) String phrase,
        List<@NotNull String> status,
        @Size(max = 40) String role,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String userId,
        @Schema(format = "uuid") @Pattern(regexp = RequestPatterns.UUID, message = RequestPatterns.UUID_MESSAGE)
        String vendorId,
        Instant createdFrom,
        Instant createdTo) {

    public static final DashboardSearchFilters NONE =
            new DashboardSearchFilters(null, null, null, null, null, null, null);

    public DashboardSearchFilters {
        status = status == null ? List.of() : status;
    }
}
