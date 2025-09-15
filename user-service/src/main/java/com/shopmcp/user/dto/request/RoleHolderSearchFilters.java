package com.shopmcp.user.dto.request;

import com.shopmcp.user.entity.UserStatus;
import com.shopmcp.user.web.EnumSelection;
import java.util.List;

public record RoleHolderSearchFilters(List<UserStatus> status) {

    public static final RoleHolderSearchFilters NONE = new RoleHolderSearchFilters(null);

    public RoleHolderSearchFilters {
        status = EnumSelection.of(status);
    }
}
