package com.shopmcp.order.repository;

import com.shopmcp.order.entity.OrderStatus;
import java.time.Instant;
import java.util.List;

public record OrderSearchCriteria(List<OrderStatus> status, String userId, String vendorId, Instant from, Instant to) {

    public OrderSearchCriteria {
        status = status == null ? List.of() : List.copyOf(status);
    }
}
