package com.shopmcp.gateway.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.gateway.email-verification")
public record EmailVerificationProperties(Duration linkTtl, Duration clockSkew, String signingKey) {

    private static final int MIN_SIGNING_KEY_LENGTH = 32;

    public EmailVerificationProperties {
        if (linkTtl == null || linkTtl.isNegative() || linkTtl.isZero()) {
            throw new IllegalStateException("shopmcp.gateway.email-verification.link-ttl must be positive");
        }
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalStateException("shopmcp.gateway.email-verification.clock-skew must not be negative");
        }
        if (signingKey == null || signingKey.length() < MIN_SIGNING_KEY_LENGTH) {
            throw new IllegalStateException("shopmcp.gateway.email-verification.signing-key must have at least "
                    + MIN_SIGNING_KEY_LENGTH + " characters");
        }
    }

    @Override
    public String toString() {
        return "EmailVerificationProperties[linkTtl=" + linkTtl + ", clockSkew=" + clockSkew + "]";
    }
}
