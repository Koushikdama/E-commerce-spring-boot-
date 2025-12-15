package com.shopmcp.inventory.web;

import java.util.List;
import java.util.Objects;

public final class EnumSelection {

    private EnumSelection() {
    }

    public static <E extends Enum<E>> List<E> of(List<E> values) {
        if (values == null) {
            return List.of();
        }
        List<E> selected = values.stream().filter(Objects::nonNull).distinct().sorted().toList();
        return selected.isEmpty() || isEveryValue(selected) ? List.of() : selected;
    }

    private static <E extends Enum<E>> boolean isEveryValue(List<E> selected) {
        return selected.size() == selected.getFirst().getDeclaringClass().getEnumConstants().length;
    }
}
