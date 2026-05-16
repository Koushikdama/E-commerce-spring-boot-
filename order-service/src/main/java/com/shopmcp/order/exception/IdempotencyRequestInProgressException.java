package com.shopmcp.order.exception;

public class IdempotencyRequestInProgressException extends RetryableShopException {

    public IdempotencyRequestInProgressException(long retryAfterSeconds) {
        super(ErrorCode.IDEMPOTENCY_REQUEST_IN_PROGRESS,
                "A request with this Idempotency-Key is still being processed.", retryAfterSeconds);
    }
}
