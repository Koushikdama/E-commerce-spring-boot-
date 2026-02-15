package com.shopmcp.notification.dto.request;

import com.shopmcp.notification.web.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(example = "{\"page\": 0, \"size\": 20, \"filters\": {}}")
public record NotificationSearchRequest(
        @Min(0) Integer page,
        @Min(1) @Max(PageQuery.MAX_SIZE) Integer size,
        NotificationSearchFilters filters) {

    public static NotificationSearchRequest orEmpty(NotificationSearchRequest request) {
        return request == null ? new NotificationSearchRequest(null, null, null) : request;
    }

    public PageQuery pageQuery() {
        return PageQuery.of(page, size);
    }

    public boolean onlyUnread() {
        return filters != null && Boolean.TRUE.equals(filters.unreadOnly());
    }
}
