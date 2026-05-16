package com.shopmcp.notification.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

@Schema(example = "{\"page\": 0, \"size\": 20, \"filters\": {}}")
public record NotificationSearchRequest(
        @Min(0) Integer page,
        @Min(1) Integer size,
        NotificationSearchFilters filters) {

    public static NotificationSearchRequest orEmpty(NotificationSearchRequest request) {
        return request == null ? new NotificationSearchRequest(null, null, null) : request;
    }

    public boolean onlyUnread() {
        return filters != null && Boolean.TRUE.equals(filters.unreadOnly());
    }
}
