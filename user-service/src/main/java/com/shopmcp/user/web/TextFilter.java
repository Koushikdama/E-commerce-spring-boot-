package com.shopmcp.user.web;

public final class TextFilter {

    private TextFilter() {
    }

    public static String of(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
