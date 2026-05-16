package com.shopmcp.order.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.shopmcp.order.entity.CouponType;
import com.shopmcp.order.validation.RequestPatterns;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record CouponRequest(
        @Pattern(regexp = RequestPatterns.COUPON_CODE, message = RequestPatterns.COUPON_CODE_MESSAGE)
        String code,
        @Size(max = 200) String description,
        @NotNull CouponType type,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal value,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal maxDiscount,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal minSubtotal,
        Instant startsAt,
        @NotNull Instant expiresAt,
        @Min(1) Integer usageLimit,
        @Min(1) Integer perUserLimit,
        Boolean active) {


    public CouponRequest {
        active = active == null || active;
    }

    public CouponRequest withPerUserLimit(int limit) {
        return new CouponRequest(code, description, type, value, maxDiscount, minSubtotal, startsAt, expiresAt,
                usageLimit, limit, active);
    }

    @JsonIgnore
    @AssertTrue(message = "expiresAt must be after startsAt")
    public boolean isPeriodValid() {
        return startsAt == null || expiresAt == null || startsAt.isBefore(expiresAt);
    }
}
