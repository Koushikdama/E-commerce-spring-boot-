package com.shopmcp.inventory.repository;

import com.google.cloud.firestore.Query;
import java.util.List;

final class EnumQueries {

    private EnumQueries() {
    }

    static Query whereAny(Query query, String field, List<? extends Enum<?>> values) {
        return switch (values.size()) {
            case 0 -> query;
            case 1 -> query.whereEqualTo(field, values.getFirst().name());
            default -> query.whereIn(field, values.stream().map(Enum::name).toList());
        };
    }
}
