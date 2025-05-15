package com.shopmcp.inventory.exception;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;

final class InvalidFormats {

    private InvalidFormats() {
    }

    static Optional<FieldViolation> violation(Throwable error) {
        return Stream.<Throwable>iterate(error, Objects::nonNull, Throwable::getCause)
                .filter(InvalidFormatException.class::isInstance)
                .map(InvalidFormatException.class::cast)
                .findFirst()
                .map(invalid -> new FieldViolation(field(invalid.getPath()), message(invalid.getTargetType()),
                        invalid.getValue()));
    }

    private static String field(List<JacksonException.Reference> path) {
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference reference : path) {
            if (reference.getPropertyName() == null) {
                field.append('[').append(reference.getIndex()).append(']');
            } else {
                field.append(field.isEmpty() ? "" : ".").append(reference.getPropertyName());
            }
        }
        return field.toString();
    }

    private static String message(Class<?> type) {
        if (!type.isEnum()) {
            return "has an invalid format";
        }
        return Arrays.stream(type.getEnumConstants())
                .map(String::valueOf)
                .collect(Collectors.joining(", ", "must be one of ", ""));
    }
}
