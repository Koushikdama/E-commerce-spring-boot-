package com.shopmcp.inventory.security;

import java.util.Set;

public record CurrentUser(String userId, String email, String name, Set<String> roles, Set<String> scopes) {

    public CurrentUser {
        roles = Set.copyOf(roles);
        scopes = Set.copyOf(scopes);
    }

    public boolean hasScope(AccessScope scope) {
        return scopes.contains(scope.name());
    }
}
