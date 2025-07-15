package com.shopmcp.order.service;

import com.shopmcp.order.entity.FulfilmentStatus;
import java.time.Instant;
import java.util.List;

public record FulfilmentFilter(String vendorId, String orderId, List<FulfilmentStatus> status, Instant from,
                               Instant to) {

    public FulfilmentFilter {
        status = status == null ? List.of() : List.copyOf(status);
    }
}
