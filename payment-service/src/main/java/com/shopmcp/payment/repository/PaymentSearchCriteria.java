package com.shopmcp.payment.repository;

import com.shopmcp.payment.entity.PaymentStatus;
import java.time.Instant;
import java.util.List;

public record PaymentSearchCriteria(List<PaymentStatus> status, String orderId, String userId, Instant from,
                                    Instant to) {

    public PaymentSearchCriteria {
        status = status == null ? List.of() : List.copyOf(status);
    }
}
