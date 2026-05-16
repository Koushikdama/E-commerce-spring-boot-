package com.shopmcp.payment.web;

import com.shopmcp.payment.config.PagingProperties;
import com.shopmcp.payment.exception.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class Paging {

    private final PagingProperties properties;

    public Paging(PagingProperties properties) {
        this.properties = properties;
    }

    public PageQuery of(Integer page, Integer size) {
        int requested = size == null ? properties.defaultSize() : size;
        if (requested < 1 || requested > properties.maxSize()) {
            throw new ValidationException("size", "must be between 1 and " + properties.maxSize(), requested);
        }
        return new PageQuery(page == null ? 0 : page, requested);
    }
}
