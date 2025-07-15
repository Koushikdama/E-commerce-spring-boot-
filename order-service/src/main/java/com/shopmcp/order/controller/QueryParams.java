package com.shopmcp.order.controller;

import com.shopmcp.order.exception.ValidationException;
import com.shopmcp.order.validation.RequestPatterns;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

final class QueryParams {

    private static final Pattern UUID = Pattern.compile(RequestPatterns.UUID);
    private static final Pattern COUPON_CODE = Pattern.compile(RequestPatterns.COUPON_CODE);
    private static final String INSTANT_MESSAGE = "must be an ISO-8601 instant";
    private static final String ORDER_MESSAGE = "must be after from";

    private QueryParams() {
    }

    static Instant instant(String value, String parameter) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new ValidationException(parameter, INSTANT_MESSAGE, value);
        }
    }

    static void requireOrdered(Instant from, Instant to, String parameter) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ValidationException(parameter, ORDER_MESSAGE, to);
        }
    }

    static String uuid(String value, String parameter) {
        if (value == null || !UUID.matcher(value).matches()) {
            throw new ValidationException(parameter, RequestPatterns.UUID_MESSAGE, value);
        }
        return value;
    }

    static String couponCode(String value) {
        if (!COUPON_CODE.matcher(value).matches()) {
            throw new ValidationException("code", RequestPatterns.COUPON_CODE_MESSAGE, value);
        }
        return value;
    }
}
