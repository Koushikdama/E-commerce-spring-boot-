package com.shopmcp.inventory.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SortRequest(
        @NotBlank @Schema(example = "createdAt") String field,
        @Schema(example = "DESC") SortDirection direction) {

    public SortRequest {
        direction = direction == null ? SortDirection.ASC : direction;
    }
}
