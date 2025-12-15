package com.shopmcp.inventory.dto.request;

import com.shopmcp.inventory.web.TextFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import org.hibernate.validator.constraints.UUID;

public record InventorySearchFilters(
        @Schema(format = "uuid") @UUID String vendorId,
        Boolean lowStockOnly) {

    public static final InventorySearchFilters NONE = new InventorySearchFilters(null, null);

    public InventorySearchFilters {
        vendorId = TextFilter.of(vendorId);
    }
}
