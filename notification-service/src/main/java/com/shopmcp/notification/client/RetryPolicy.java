package com.shopmcp.notification.client;

import com.shopmcp.notification.config.ResilienceProperties;
import java.io.IOException;
import java.util.concurrent.TimeoutException;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.util.retry.Retry;
import reactor.util.retry.RetryBackoffSpec;

public final class RetryPolicy {

    private static final int BAD_GATEWAY = 502;
    private static final int SERVICE_UNAVAILABLE = 503;
    private static final int GATEWAY_TIMEOUT = 504;

    private RetryPolicy() {
    }

    public static boolean isTransient(Throwable error) {
        return switch (error) {
            case TimeoutException timeout -> true;
            case WebClientRequestException request -> true;
            case IOException io -> true;
            case WebClientResponseException response -> isTransientStatus(response.getStatusCode().value());
            default -> false;
        };
    }

    public static RetryBackoffSpec transientRetry(ResilienceProperties.Retry retry) {
        return Retry.backoff(retry.maxRetries(), retry.firstBackoff())
                .filter(RetryPolicy::isTransient)
                .onRetryExhaustedThrow((spec, signal) -> signal.failure());
    }

    private static boolean isTransientStatus(int status) {
        return status == BAD_GATEWAY || status == SERVICE_UNAVAILABLE || status == GATEWAY_TIMEOUT;
    }
}
