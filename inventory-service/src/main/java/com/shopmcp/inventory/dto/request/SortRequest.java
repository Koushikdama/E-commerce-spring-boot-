package com.shopmcp.inventory.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record SortRequest(
        @NotBlank @Schema(example = "createdAt") String field,
        @Schema(example = "DESC") SortDirection direction) {

    public SortRequest {
        direction = direction == null ? SortDirection.ASC : direction;
    }

    public static List<SortRequest> specified(List<SortRequest> sort) {
        return sort == null ? List.of() : sort.stream().filter(SortRequest::namesField).toList();
    }

    private static boolean namesField(SortRequest request) {
        return request != null && request.field() != null && !request.field().isBlank();
    }
}
