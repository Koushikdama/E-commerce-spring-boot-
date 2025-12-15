package com.shopmcp.inventory.dto.request;

import com.shopmcp.inventory.entity.StockMovementType;
import com.shopmcp.inventory.web.EnumSelection;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import java.time.Instant;
import java.util.List;

public record MovementFilter(List<StockMovementType> type, Instant createdFrom, Instant createdTo) {

    public static final MovementFilter NONE = new MovementFilter(null, null, null);

    public MovementFilter {
        type = EnumSelection.of(type);
    }

    @AssertTrue(message = "createdFrom must be before createdTo")
    @Schema(hidden = true)
    public boolean isRangeValid() {
        return createdFrom == null || createdTo == null || createdFrom.isBefore(createdTo);
    }
}
