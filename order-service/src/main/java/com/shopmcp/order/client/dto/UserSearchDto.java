package com.shopmcp.order.client.dto;

import com.shopmcp.order.dto.request.SortRequest;
import java.time.Instant;
import java.util.List;

public record UserSearchDto(int page, int size, List<SortRequest> sort, Filters filters) {

    public record Filters(String phrase, List<String> status, String role, Instant createdFrom, Instant createdTo) {
    }
}
