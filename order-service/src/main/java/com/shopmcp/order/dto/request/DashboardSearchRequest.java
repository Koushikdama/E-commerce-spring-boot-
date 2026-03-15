package com.shopmcp.order.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(example = "{\"type\": \"ORDERS\", \"page\": 0, \"size\": 20, \"sort\": [], \"filters\": {}}")
public record DashboardSearchRequest(
        @NotNull DashboardSearchType type,
        @Min(0) @Schema(example = "0") Integer page,
        @Min(1) @Max(100) @Schema(example = "20") Integer size,
        @Size(max = 1, message = "only one sort field is supported") List<@Valid @NotNull SortRequest> sort,
        @Valid DashboardSearchFilters filters) {

    public DashboardSearchRequest {
        sort = SortRequest.specified(sort);
        filters = filters == null ? DashboardSearchFilters.NONE : filters;
    }
}
