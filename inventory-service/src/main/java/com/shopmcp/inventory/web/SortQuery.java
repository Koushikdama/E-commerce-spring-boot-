package com.shopmcp.inventory.web;

import com.shopmcp.inventory.dto.request.SortDirection;
import com.shopmcp.inventory.dto.request.SortRequest;
import com.shopmcp.inventory.exception.ValidationException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record SortQuery(String field, boolean descending) {

    private static final String PARAMETER = "sort";
    private static final String SEPARATOR = ",";
    private static final String DESC = "desc";
    private static final String ASC = "asc";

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

    public static SortQuery parse(String sort, Set<String> allowedFields, SortQuery defaultSort) {
        if (sort == null || sort.isBlank()) {
            return defaultSort;
        }
        String[] parts = sort.split(SEPARATOR, -1);
        String field = parts[0].trim();
        if (!allowedFields.contains(field) || parts.length > 2) {
            throw new ValidationException(PARAMETER, "must be one of " + allowedFields, sort);
        }
        if (parts.length == 1) {
            return new SortQuery(field, false);
        }
        String direction = parts[1].trim().toLowerCase(Locale.ROOT);
        if (!DESC.equals(direction) && !ASC.equals(direction)) {
            throw new ValidationException(PARAMETER, "direction must be asc or desc", sort);
        }
        return new SortQuery(field, DESC.equals(direction));
    }
}
