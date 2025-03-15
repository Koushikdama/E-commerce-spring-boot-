package com.shopmcp.vendor.web;

import com.shopmcp.vendor.dto.request.SortDirection;
import com.shopmcp.vendor.dto.request.SortRequest;
import com.shopmcp.vendor.exception.ValidationException;
import java.util.List;
import java.util.Set;

public record SortQuery(String field, boolean descending) {

    private static final String PARAMETER = "sort";

    public static SortQuery of(List<SortRequest> sort, Set<String> allowedFields, SortQuery defaultSort) {
        if (sort.isEmpty()) {
            return defaultSort;
        }
        SortRequest requested = sort.getFirst();
        if (!allowedFields.contains(requested.field())) {
            throw new ValidationException(PARAMETER, "field must be one of " + allowedFields, requested.field());
        }
        return new SortQuery(requested.field(), requested.direction() == SortDirection.DESC);
    }
}
