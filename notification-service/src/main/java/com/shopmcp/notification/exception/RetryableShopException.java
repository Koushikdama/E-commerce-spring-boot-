package com.shopmcp.notification.exception;

import java.util.Map;
import java.util.OptionalLong;
import org.springframework.http.HttpStatus;

public class RetryableShopException extends ShopException {

    private final OptionalLong retryAfterSeconds;

    public RetryableShopException(ErrorCode errorCode, String detail, long retryAfterSeconds) {
        super(errorCode, detail);
        this.retryAfterSeconds = OptionalLong.of(retryAfterSeconds);
    }

    public RetryableShopException(String code, HttpStatus status, String title, String detail,
                                  long retryAfterSeconds, Throwable cause) {
        super(code, status, title, detail, Map.of(), cause);
        this.retryAfterSeconds = OptionalLong.of(retryAfterSeconds);
    }

    public RetryableShopException(String code, HttpStatus status, String title, String detail, Throwable cause) {
        super(code, status, title, detail, Map.of(), cause);
        this.retryAfterSeconds = OptionalLong.empty();
    }

    public OptionalLong retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
