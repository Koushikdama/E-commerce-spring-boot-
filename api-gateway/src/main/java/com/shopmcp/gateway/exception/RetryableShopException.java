package com.shopmcp.gateway.exception;

import java.util.Map;
import java.util.OptionalLong;
import org.springframework.http.HttpStatus;

public class RetryableShopException extends ShopException {

    private final Long retryAfterSeconds;

    public RetryableShopException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
        this.retryAfterSeconds = null;
    }

    public RetryableShopException(ErrorCode errorCode, String detail, long retryAfterSeconds) {
        super(errorCode, detail);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public RetryableShopException(String code, HttpStatus status, String title, String detail, Throwable cause) {
        super(code, status, title, detail, Map.of(), cause);
        this.retryAfterSeconds = null;
    }

    public RetryableShopException(String code, HttpStatus status, String title, String detail,
                                  long retryAfterSeconds, Throwable cause) {
        super(code, status, title, detail, Map.of(), cause);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public OptionalLong retryAfterSeconds() {
        return retryAfterSeconds == null ? OptionalLong.empty() : OptionalLong.of(retryAfterSeconds);
    }
}
