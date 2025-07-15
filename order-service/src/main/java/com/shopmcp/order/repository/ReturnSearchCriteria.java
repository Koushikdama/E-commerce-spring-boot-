package com.shopmcp.order.repository;

import com.shopmcp.order.entity.ReturnStatus;
import java.util.List;

public record ReturnSearchCriteria(String userId, String vendorId, List<ReturnStatus> status) {

    public ReturnSearchCriteria {
        status = status == null ? List.of() : List.copyOf(status);
    }
}
