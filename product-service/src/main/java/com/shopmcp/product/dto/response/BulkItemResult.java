package com.shopmcp.product.dto.response;

import java.math.BigDecimal;

public record BulkItemResult(String productId, BulkItemStatus status, String code, String message,
                             BigDecimal price, BigDecimal mrp) {

    public static BulkItemResult ok(String productId, BigDecimal price, BigDecimal mrp) {
        return new BulkItemResult(productId, BulkItemStatus.OK, null, null, price, mrp);
    }

    public static BulkItemResult failed(String productId, String code, String message) {
        return new BulkItemResult(productId, BulkItemStatus.FAILED, code, message, null, null);
    }
}
