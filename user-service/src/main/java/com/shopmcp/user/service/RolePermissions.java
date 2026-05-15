package com.shopmcp.user.service;

import com.shopmcp.user.security.SystemRole;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record RolePermissions(Map<String, Set<String>> byRole, List<String> all) {

    public RolePermissions {
        byRole = Map.copyOf(byRole);
        all = List.copyOf(all);
    }

    public List<String> effective(Collection<String> roles) {
        if (roles.contains(SystemRole.ADMIN.name())) {
            return all;
        }
        return union(roles);
    }

    public List<String> claims(Collection<String> roles) {
        if (roles.contains(SystemRole.ADMIN.name())) {
            return List.of();
        }
        return union(roles);
    }

    private List<String> union(Collection<String> roles) {
        return roles.stream()
                .flatMap(role -> byRole.getOrDefault(role, Set.of()).stream())
                .distinct()
                .sorted()
                .toList();
    }
}
