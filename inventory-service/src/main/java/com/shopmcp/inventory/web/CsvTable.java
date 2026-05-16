package com.shopmcp.inventory.web;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CsvTable<T> {

    private static final String SEPARATOR = ",";
    private static final String LINE_END = "\r\n";
    private static final String QUOTE = "\"";
    private static final String FORMULA_STARTS = "=+-@\t\r";
    private static final String NEEDS_QUOTES = ",\"\r\n";

    private final List<String> headers = new ArrayList<>();
    private final List<Function<T, Object>> values = new ArrayList<>();

    private CsvTable() {
    }

    public static <T> CsvTable<T> create() {
        return new CsvTable<>();
    }

    public CsvTable<T> column(String header, Function<T, Object> value) {
        headers.add(header);
        values.add(value);
        return this;
    }

    public String write(List<T> rows) {
        StringBuilder csv = new StringBuilder(String.join(SEPARATOR, headers)).append(LINE_END);
        rows.forEach(row -> csv.append(values.stream()
                        .map(value -> cell(value.apply(row)))
                        .collect(Collectors.joining(SEPARATOR)))
                .append(LINE_END));
        return csv.toString();
    }

    static String cell(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (value instanceof CharSequence && !text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        boolean quoted = text.chars().anyMatch(character -> NEEDS_QUOTES.indexOf(character) >= 0);
        return quoted ? QUOTE + text.replace(QUOTE, QUOTE + QUOTE) + QUOTE : text;
    }
}
