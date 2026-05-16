package com.shopmcp.inventory.service;

import com.shopmcp.inventory.exception.ErrorCode;
import com.shopmcp.inventory.exception.ShopException;
import com.shopmcp.inventory.exception.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BulkRows {

    static final String ITEMS = "items";
    static final String ROW_FAILED = "This row could not be processed. Try it again.";
    private static final Logger log = LoggerFactory.getLogger(BulkRows.class);

    private BulkRows() {
    }

    static void requireValid(List<String> productIds, int maxItems) {
        if (productIds.size() > maxItems) {
            throw new ValidationException(ITEMS, "must contain at most " + maxItems + " rows", productIds.size());
        }
        Set<String> seen = new HashSet<>();
        productIds.stream()
                .filter(productId -> !seen.add(productId))
                .findFirst()
                .ifPresent(duplicate -> {
                    throw new ValidationException(ITEMS, "must not contain a product twice", duplicate);
                });
    }

    static String code(Throwable error) {
        return error instanceof ShopException known ? known.getCode() : ErrorCode.INTERNAL_ERROR.name();
    }

    static String message(String productId, Throwable error) {
        if (error instanceof ShopException known) {
            return known.getMessage();
        }
        log.atWarn().setMessage("Bulk row failed")
                .addKeyValue("productId", productId)
                .setCause(error)
                .log();
        return ROW_FAILED;
    }
}
