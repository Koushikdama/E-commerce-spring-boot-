package com.shopmcp.gateway.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.gateway")
public record GatewayProperties(ServiceUrls services, List<String> corsAllowedOrigins, Duration corsMaxAge,
                                Duration clientConnectTimeout, Duration retryAfter, RateLimits rateLimits) {

    public GatewayProperties {
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : List.copyOf(corsAllowedOrigins);
        requirePositive(corsMaxAge, "cors-max-age");
        requirePositive(clientConnectTimeout, "client-connect-timeout");
        requirePositive(retryAfter, "retry-after");
    }

    public int clientConnectTimeoutMillis() {
        return Math.toIntExact(clientConnectTimeout.toMillis());
    }

    private static void requirePositive(Duration value, String name) {
        if (value == null || value.isNegative() || value.isZero()) {
            throw new IllegalStateException("shopmcp.gateway." + name + " must be positive");
        }
    }

    public record ServiceUrls(String userService, String vendorService, String productService,
                              String inventoryService, String cartService, String orderService,
                              String paymentService, String notificationService) {
    }

    public record RateLimits(int authPerMinute, int userPerMinute, Duration idleExpiry, long maxTrackedKeys) {

        public RateLimits {
            requirePositive(idleExpiry, "rate-limits.idle-expiry");
            if (maxTrackedKeys < 1) {
                throw new IllegalStateException("shopmcp.gateway.rate-limits.max-tracked-keys must be positive");
            }
        }
    }
}
