package com.shopmcp.user.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.permissions")
public record PermissionCatalogProperties(List<PermissionDefinition> catalog) {

    public PermissionCatalogProperties {
        if (catalog == null || catalog.isEmpty()) {
            throw new IllegalStateException("shopmcp.permissions.catalog must list at least one permission");
        }
        catalog = List.copyOf(catalog);
    }

    public List<String> ids() {
        return catalog.stream().map(PermissionDefinition::id).sorted().toList();
    }

    public boolean contains(String id) {
        return catalog.stream().anyMatch(permission -> permission.id().equals(id));
    }

    public record PermissionDefinition(String id, String description) {
    }
}
