package com.shopmcp.order.config;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.order")
public record OrderProperties(Duration paymentWindow, Duration paymentLockLease, int reservationTtlMinutes,
                              Shipping shipping, ExpiryJob expiryJob, Idempotency idempotency, Returns returns,
                              Payouts payouts, Coupons coupons, Support support, Cancellation cancellation,
                              Dashboard dashboard) {

    public record Shipping(BigDecimal freeThreshold, BigDecimal fee) {
    }

    public record ExpiryJob(Duration fixedDelay, Duration initialDelay, int batchSize, int concurrency) {
    }

    public record Returns(Duration window, Duration retryAfter, int retryBatchSize) {
    }

    public record Coupons(BigDecimal lowestPayable, int defaultPerUserLimit, int maxUsageLimit,
                          int maxPerUserLimit, BigDecimal maxPercent) {
    }

    public record Payouts(BigDecimal commissionPercent, int maxEarningsPerPayout) {
    }

    public record Idempotency(Duration ttl, Duration staleClaimAfter, String cleanupCron, int cleanupBatchSize,
                              Duration retryAfter) {
    }

    public record Support(int maxMessages) {
    }

    public record Cancellation(int minManagedReasonLength) {
    }

    public record Dashboard(Duration defaultPeriod) {
    }
}
