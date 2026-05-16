package com.shopmcp.inventory.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.UUID;

public record BulkRestockItem(
        @NotBlank @UUID String productId,
        @NotNull @Min(1) @Max(100000) Integer quantity,
        @Size(max = 255) String note) {
}
