package com.shopmcp.inventory.dto.response;

public record BulkItemResult(String productId, BulkItemStatus status, String code, String message,
                             Integer availableQuantity) {

    public static BulkItemResult ok(String productId, int availableQuantity) {
        return new BulkItemResult(productId, BulkItemStatus.OK, null, null, availableQuantity);
    }

    public static BulkItemResult failed(String productId, String code, String message) {
        return new BulkItemResult(productId, BulkItemStatus.FAILED, code, message, null);
    }
}
