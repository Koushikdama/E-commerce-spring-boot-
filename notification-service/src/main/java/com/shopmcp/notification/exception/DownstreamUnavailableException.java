package com.shopmcp.notification.exception;

public class DownstreamUnavailableException extends RetryableShopException {

    public DownstreamUnavailableException(String service, Throwable cause) {
        super(ErrorCode.DOWNSTREAM_UNAVAILABLE.name(), ErrorCode.DOWNSTREAM_UNAVAILABLE.status(),
                ErrorCode.DOWNSTREAM_UNAVAILABLE.title(),
                service + " is temporarily unavailable. Please retry shortly.", cause);
    }
}
