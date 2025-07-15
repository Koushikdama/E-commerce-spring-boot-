package com.shopmcp.order.dto.request;

public record CouponSearchFilters(
        Boolean active) {

    public static final CouponSearchFilters NONE = new CouponSearchFilters(null);
}
