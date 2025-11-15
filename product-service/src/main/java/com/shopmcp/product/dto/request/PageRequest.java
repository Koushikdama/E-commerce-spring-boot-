package com.shopmcp.product.dto.request;

import com.shopmcp.product.web.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(example = "{\"page\": 0, \"size\": 20}")
public record PageRequest(
        @Min(0) Integer page,
        @Min(1) @Max(PageQuery.MAX_SIZE) Integer size) {

    public static PageQuery toQuery(PageRequest request) {
        return request == null ? PageQuery.of(null, null) : PageQuery.of(request.page(), request.size());
    }
}
