package com.shopmcp.inventory.validation;

import com.shopmcp.inventory.dto.request.SortRequest;
import com.shopmcp.inventory.exception.ValidationException;
import com.shopmcp.inventory.web.SortQuery;
import java.util.List;
import java.util.Set;

public final class MovementSort {

    public static final SortQuery FIXED = new SortQuery("createdAt", true);
    private static final String PARAMETER = "sort";

    private MovementSort() {
    }

    public static void requireFixed(List<SortRequest> sort) {
        if (!FIXED.equals(SortQuery.of(sort, Set.of(FIXED.field()), FIXED))) {
            throw new ValidationException(PARAMETER, "only " + FIXED.field() + " DESC is supported",
                    sort.getFirst().direction());
        }
    }
}
