package com.shopmcp.product.web;

import java.util.EnumSet;
import java.util.List;

public final class EnumSelection {

    private EnumSelection() {
    }

    public static <E extends Enum<E>> List<E> of(List<E> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        EnumSet<E> selected = EnumSet.copyOf(values);
        boolean everything = EnumSet.complementOf(selected).isEmpty();
        return everything ? List.of() : List.copyOf(selected);
    }
}
