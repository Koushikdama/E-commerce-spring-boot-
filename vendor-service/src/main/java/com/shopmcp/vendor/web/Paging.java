package com.shopmcp.vendor.web;

import com.shopmcp.vendor.config.PagingProperties;
import com.shopmcp.vendor.exception.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class Paging {

    private static final int FIRST_PAGE = 0;

    private final PagingProperties properties;

    public Paging(PagingProperties properties) {
        this.properties = properties;
    }

    public PageQuery of(Integer page, Integer size) {
        int resolvedPage = page == null ? FIRST_PAGE : page;
        int resolvedSize = size == null ? properties.defaultSize() : size;
        if (resolvedPage >= FIRST_PAGE && (resolvedSize < 1 || resolvedSize > properties.maxSize())) {
            throw new ValidationException("size", "must be between 1 and " + properties.maxSize(), resolvedSize);
        }
        return new PageQuery(resolvedPage, resolvedSize);
    }
}
