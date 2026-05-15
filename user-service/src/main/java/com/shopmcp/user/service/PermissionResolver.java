package com.shopmcp.user.service;

import com.shopmcp.user.config.PermissionCatalogProperties;
import com.shopmcp.user.entity.Role;
import com.shopmcp.user.repository.RoleRepository;
import java.util.Set;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class PermissionResolver {

    private final RoleRepository roleRepository;
    private final PermissionCatalogProperties catalog;

    public PermissionResolver(RoleRepository roleRepository, PermissionCatalogProperties catalog) {
        this.roleRepository = roleRepository;
        this.catalog = catalog;
    }

    public Mono<RolePermissions> load() {
        return roleRepository.findAll()
                .filter(role -> !role.system())
                .collectMap(Role::name, role -> Set.copyOf(role.permissions()))
                .map(byRole -> new RolePermissions(byRole, catalog.ids()));
    }
}
