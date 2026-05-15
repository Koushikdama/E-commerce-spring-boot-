package com.shopmcp.gateway.access;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.gateway.access")
public record AccessProperties(List<PermissionDefinition> permissionCatalog, List<RoleDefinition> roles,
                               Map<String, List<String>> scopes, List<AccessRule> rules) {

    public AccessProperties {
        permissionCatalog = copy(permissionCatalog);
        roles = copy(roles);
        scopes = copy(scopes);
        rules = copy(rules);
    }

    public record PermissionDefinition(String id, String description, PermissionScope scope) {
    }

    public record RoleDefinition(String id, String name, String description, List<String> permissions) {

        public RoleDefinition {
            permissions = copy(permissions);
        }
    }

    public record AccessRule(String id, List<String> methods, List<String> paths, AccessLevel access,
                             List<String> anyOf, Map<String, List<String>> scopes) {

        public AccessRule {
            methods = copy(methods);
            paths = copy(paths);
            access = access == null ? AccessLevel.PERMISSION : access;
            anyOf = copy(anyOf);
            scopes = copy(scopes);
        }
    }

    private static <T> List<T> copy(List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    private static Map<String, List<String>> copy(Map<String, List<String>> scopes) {
        if (scopes == null) {
            return Map.of();
        }
        Map<String, List<String>> copied = new LinkedHashMap<>();
        scopes.forEach((name, permissions) -> copied.put(name, copy(permissions)));
        return Collections.unmodifiableMap(copied);
    }
}
