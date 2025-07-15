package com.shopmcp.order.service;

import com.shopmcp.order.entity.OrderStatus;
import java.time.Instant;
import java.util.List;

public record OrderFilter(List<OrderStatus> status, String userId, String vendorId, Instant from, Instant to) {

    public OrderFilter {
        status = status == null ? List.of() : List.copyOf(status);
    }

    public static OrderFilter byStatus(OrderStatus status) {
        return new OrderFilter(List.of(status), null, null, null, null);
    }
}
