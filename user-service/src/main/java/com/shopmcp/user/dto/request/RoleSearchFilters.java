package com.shopmcp.user.dto.request;

import com.shopmcp.user.entity.RoleType;
import com.shopmcp.user.web.EnumSelection;
import com.shopmcp.user.web.TextFilter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RoleSearchFilters(
        @Size(max = 100) String phrase,
        List<@NotNull RoleType> type) {

    public static final RoleSearchFilters NONE = new RoleSearchFilters(null, null);

    public RoleSearchFilters {
        phrase = TextFilter.of(phrase);
        type = EnumSelection.of(type);
    }
}
