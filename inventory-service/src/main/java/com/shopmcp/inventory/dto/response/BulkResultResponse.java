package com.shopmcp.inventory.dto.response;

import java.util.List;

public record BulkResultResponse(int total, int succeeded, int failed, List<BulkItemResult> results) {

    public static BulkResultResponse of(List<BulkItemResult> results) {
        int succeeded = (int) results.stream().filter(result -> result.status() == BulkItemStatus.OK).count();
        return new BulkResultResponse(results.size(), succeeded, results.size() - succeeded, results);
    }
}
