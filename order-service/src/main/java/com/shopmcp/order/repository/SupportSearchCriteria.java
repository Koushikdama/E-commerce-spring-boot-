package com.shopmcp.order.repository;

import com.shopmcp.order.entity.SupportQueryStatus;
import com.shopmcp.order.entity.SupportQueryType;
import java.util.List;

public record SupportSearchCriteria(String userId, List<SupportQueryType> type, List<SupportQueryStatus> status) {

    public SupportSearchCriteria {
        type = type == null ? List.of() : List.copyOf(type);
        status = status == null ? List.of() : List.copyOf(status);
    }
}
