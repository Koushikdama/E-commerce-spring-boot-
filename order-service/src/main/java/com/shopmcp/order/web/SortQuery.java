package com.shopmcp.order.web;

import com.shopmcp.order.dto.request.SortDirection;
import com.shopmcp.order.dto.request.SortRequest;
import com.shopmcp.order.exception.ValidationException;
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

    public static void requireNewestFirst(List<SortRequest> sort, String field) {
        SortQuery newestFirst = new SortQuery(field, true);
        if (!newestFirst.equals(of(sort, Set.of(field), newestFirst))) {
            throw new ValidationException(PARAMETER, "only " + field + " DESC is supported",
                    sort.getFirst().direction());
        }
    }
}
