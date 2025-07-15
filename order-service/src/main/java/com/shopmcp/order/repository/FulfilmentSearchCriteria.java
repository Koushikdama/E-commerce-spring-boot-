package com.shopmcp.order.repository;

import com.shopmcp.order.entity.FulfilmentStatus;
import java.time.Instant;
import java.util.List;

public record FulfilmentSearchCriteria(String vendorId, String orderId, List<FulfilmentStatus> status, Instant from,
                                       Instant to) {

    public FulfilmentSearchCriteria {
        status = status == null ? List.of() : List.copyOf(status);
    }
}
