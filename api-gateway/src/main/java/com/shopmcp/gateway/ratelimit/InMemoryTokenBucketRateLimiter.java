package com.shopmcp.gateway.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shopmcp.gateway.config.GatewayProperties.RateLimits;
import java.util.function.LongSupplier;

public class InMemoryTokenBucketRateLimiter {

    private final int capacityPerMinute;
    private final LongSupplier clock;
    private final Cache<String, TokenBucket> buckets;

    public InMemoryTokenBucketRateLimiter(int capacityPerMinute, RateLimits limits) {
        this(capacityPerMinute, limits, System::nanoTime);
    }

    public InMemoryTokenBucketRateLimiter(int capacityPerMinute, RateLimits limits, LongSupplier clock) {
        this.capacityPerMinute = capacityPerMinute;
        this.clock = clock;
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(limits.idleExpiry())
                .maximumSize(limits.maxTrackedKeys())
                .build();
    }

    public RateLimitDecision tryAcquire(String key) {
        long now = clock.getAsLong();
        TokenBucket bucket = buckets.get(key, ignored -> new TokenBucket(capacityPerMinute, now));
        if (bucket.tryConsume(now)) {
            return RateLimitDecision.permit();
        }
        return RateLimitDecision.reject(bucket.secondsUntilNextToken(now));
    }
}
