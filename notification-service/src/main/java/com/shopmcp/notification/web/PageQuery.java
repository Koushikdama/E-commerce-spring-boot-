package com.shopmcp.notification.web;

import com.shopmcp.notification.exception.ValidationException;

public record PageQuery(int page, int size) {

    public PageQuery {
        if (page < 0) {
            throw new ValidationException("page", "must be greater than or equal to 0", page);
        }
        if (size < 1) {
            throw new ValidationException("size", "must be greater than or equal to 1", size);
        }
    }

    public int offset() {
        return page * size;
    }
}
