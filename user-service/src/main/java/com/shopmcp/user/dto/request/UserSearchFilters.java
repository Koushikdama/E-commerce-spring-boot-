package com.shopmcp.user.dto.request;

import com.shopmcp.user.entity.UserStatus;
import com.shopmcp.user.validation.ValidationPatterns;
import com.shopmcp.user.web.EnumSelection;
import com.shopmcp.user.web.TextFilter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record UserSearchFilters(
        @Size(max = 100) String phrase,
        List<@NotNull UserStatus> status,
        @Pattern(regexp = ValidationPatterns.ROLE_NAME) String role,
        Instant createdFrom,
        Instant createdTo) {

    public static final UserSearchFilters NONE = new UserSearchFilters(null, null, null, null, null);

    public UserSearchFilters {
        phrase = TextFilter.of(phrase);
        role = TextFilter.of(role);
        status = EnumSelection.of(status);
    }

    public boolean hasDateRange() {
        return createdFrom != null || createdTo != null;
    }
}
