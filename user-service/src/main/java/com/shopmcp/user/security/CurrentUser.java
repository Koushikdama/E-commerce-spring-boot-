package com.shopmcp.user.security;

import java.util.Set;

public record CurrentUser(String userId, String email, String name, Set<String> roles) {

    public CurrentUser {
        roles = Set.copyOf(roles);
    }

    public boolean isAdmin() {
        return roles.contains(SystemRole.ADMIN.name());
    }
}
