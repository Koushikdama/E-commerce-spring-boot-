package com.shopmcp.inventory.dto.request;

import com.shopmcp.inventory.web.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SearchRequest<F>(
        @Min(0) @Schema(example = "0") Integer page,
        @Min(1) @Max(100) @Schema(example = "20") Integer size,
        @Size(max = 1, message = "only one sort field is supported") List<@Valid @NotNull SortRequest> sort,
        @Valid F filters) {

    public SearchRequest {
        sort = sort == null ? List.of() : sort;
    }

    public PageQuery pageQuery() {
        return PageQuery.of(page, size);
    }

    public F filtersOr(F fallback) {
        return filters == null ? fallback : filters;
    }
}
