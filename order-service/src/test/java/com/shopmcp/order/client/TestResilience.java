package com.shopmcp.order.client;

import com.shopmcp.order.config.ResilienceProperties;
import java.time.Duration;

public final class TestResilience {

    public static final ResilienceProperties PROPERTIES = new ResilienceProperties(
            new ResilienceProperties.Retry(2, Duration.ofMillis(200), 1, 2),
            new ResilienceProperties.CircuitBreaker(50f, 20, Duration.ofSeconds(30)), Duration.ofSeconds(2),
            Duration.ofSeconds(1), Duration.ofSeconds(3), Duration.ofSeconds(30));

    private TestResilience() {
    }

    public static DownstreamGuard guard() {
        return new DownstreamGuard(PROPERTIES);
    }
}
