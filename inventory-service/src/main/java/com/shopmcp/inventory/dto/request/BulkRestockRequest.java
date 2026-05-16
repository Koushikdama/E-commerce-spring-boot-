package com.shopmcp.inventory.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(example = """
        {"items":[{"productId":"5a1c3e7f-2b4d-4f6a-8c9e-1d3f5a7b9c20","quantity":10,"note":"Weekly delivery"}]}""")
public record BulkRestockRequest(@NotEmpty List<@Valid @NotNull BulkRestockItem> items) {
}
