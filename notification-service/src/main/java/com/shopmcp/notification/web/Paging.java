package com.shopmcp.notification.web;

import com.shopmcp.notification.config.PagingProperties;
import com.shopmcp.notification.exception.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class Paging {

    private final PagingProperties properties;

    public Paging(PagingProperties properties) {
        this.properties = properties;
    }

    public PageQuery of(Integer page, Integer size) {
        int resolvedSize = size == null ? properties.defaultSize() : size;
        if (resolvedSize < 1 || resolvedSize > properties.maxSize()) {
            throw new ValidationException("size", "must be between 1 and " + properties.maxSize(), resolvedSize);
        }
        return new PageQuery(page == null ? 0 : page, resolvedSize);
    }
}
