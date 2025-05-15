package com.shopmcp.inventory.validation;

import com.shopmcp.inventory.dto.request.SortRequest;
import com.shopmcp.inventory.web.SortQuery;
import java.util.List;
import java.util.Set;

public final class InventorySort {

    public static final Set<String> FIELDS = Set.of("updatedAt", "availableQuantity", "createdAt");
    public static final SortQuery DEFAULT = new SortQuery("updatedAt", true);

    private InventorySort() {
    }

    public static SortQuery of(List<SortRequest> sort) {
        return SortQuery.of(sort, FIELDS, DEFAULT);
    }
}
