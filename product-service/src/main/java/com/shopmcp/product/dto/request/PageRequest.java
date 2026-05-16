package com.shopmcp.product.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

@Schema(example = "{\"page\": 0, \"size\": 20}")
public record PageRequest(
        @Min(0) Integer page,
        @Min(1) Integer size) {

    public static PageRequest orEmpty(PageRequest request) {
        return request == null ? new PageRequest(null, null) : request;
    }
}
