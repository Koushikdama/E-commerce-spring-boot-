package com.shopmcp.gateway.access;

import com.shopmcp.gateway.security.ShopClaims;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPatternParser;

@Component
public class AccessPolicy {

    private final Set<String> delegable;
    private final Map<String, Set<String>> rolePermissions;
    private final Map<String, Set<String>> scopes;
    private final List<CompiledRule> rules;

    public AccessPolicy(AccessProperties properties) {
        validate(properties);
        this.delegable = properties.permissionCatalog().stream()
                .filter(permission -> permission.scope() == PermissionScope.DELEGABLE)
                .map(AccessProperties.PermissionDefinition::id)
                .collect(Collectors.toUnmodifiableSet());
        this.rolePermissions = properties.roles().stream()
                .collect(Collectors.toUnmodifiableMap(AccessProperties.RoleDefinition::id,
                        role -> Set.copyOf(role.permissions())));
        this.scopes = compile(properties.scopes());
        this.rules = properties.rules().stream().map(AccessPolicy::compile).toList();
    }

    public Optional<CompiledRule> match(HttpMethod method, PathContainer path) {
        return rules.stream().filter(rule -> rule.matches(method, path)).findFirst();
    }

    public Set<String> effectivePermissions(Jwt jwt) {
        Set<String> permissions = new HashSet<>();
        claim(jwt, ShopClaims.ROLES)
                .forEach(role -> permissions.addAll(rolePermissions.getOrDefault(role, Set.of())));
        claim(jwt, ShopClaims.PERMISSIONS).stream().filter(delegable::contains).forEach(permissions::add);
        return Set.copyOf(permissions);
    }

    public Set<String> scopes(HttpMethod method, PathContainer path, Jwt jwt) {
        Set<String> permissions = effectivePermissions(jwt);
        Set<String> granted = new HashSet<>(granted(scopes, permissions));
        match(method, path).ifPresent(rule -> granted.addAll(granted(rule.scopes(), permissions)));
        return Set.copyOf(granted);
    }

    public List<String> roles(Jwt jwt) {
        return claim(jwt, ShopClaims.ROLES).stream().sorted().toList();
    }

    private static List<String> claim(Jwt jwt, String name) {
        List<String> values = jwt.getClaimAsStringList(name);
        return values == null ? List.of() : values;
    }

    private static CompiledRule compile(AccessProperties.AccessRule rule) {
        return new CompiledRule(rule.id(),
                rule.methods().stream().map(HttpMethod::valueOf).collect(Collectors.toUnmodifiableSet()),
                rule.paths().stream().map(PathPatternParser.defaultInstance::parse).toList(),
                rule.access(), Set.copyOf(rule.anyOf()), compile(rule.scopes()));
    }

    private static Map<String, Set<String>> compile(Map<String, List<String>> scopes) {
        return scopes.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, scope -> Set.copyOf(scope.getValue())));
    }

    private static Set<String> granted(Map<String, Set<String>> scopes, Set<String> permissions) {
        return scopes.entrySet().stream()
                .filter(scope -> scope.getValue().stream().anyMatch(permissions::contains))
                .map(Map.Entry::getKey)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static void validate(AccessProperties properties) {
        Set<String> catalog = properties.permissionCatalog().stream()
                .map(AccessProperties.PermissionDefinition::id)
                .collect(Collectors.toUnmodifiableSet());
        List<String> problems = new ArrayList<>();
        duplicates(properties.permissionCatalog(), AccessProperties.PermissionDefinition::id)
                .forEach(id -> problems.add("duplicate permission " + id));
        properties.permissionCatalog().stream().filter(permission -> permission.scope() == null)
                .forEach(permission -> problems.add("permission " + permission.id() + " has no scope"));
        duplicates(properties.roles(), AccessProperties.RoleDefinition::id)
                .forEach(id -> problems.add("duplicate role " + id));
        duplicates(properties.rules(), AccessProperties.AccessRule::id)
                .forEach(id -> problems.add("duplicate rule " + id));
        properties.roles().forEach(role -> unknown(role.permissions(), catalog)
                .forEach(permission -> problems.add("role " + role.id() + " has unknown permission " + permission)));
        problems.addAll(scopeProblems("access", properties.scopes(), catalog));
        properties.rules().forEach(rule -> problems.addAll(ruleProblems(rule, catalog)));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Invalid shopmcp.gateway.access configuration: " + problems);
        }
    }

    private static List<String> ruleProblems(AccessProperties.AccessRule rule, Set<String> catalog) {
        List<String> problems = new ArrayList<>();
        if (rule.paths().isEmpty()) {
            problems.add("rule " + rule.id() + " has no paths");
        }
        boolean needsPermissions = rule.access() == AccessLevel.PERMISSION;
        if (needsPermissions == rule.anyOf().isEmpty()) {
            problems.add("rule " + rule.id() + (needsPermissions ? " needs any-of permissions"
                    : " must not list permissions for access " + rule.access()));
        }
        unknown(rule.anyOf(), catalog)
                .forEach(permission -> problems.add("rule " + rule.id() + " has unknown permission " + permission));
        problems.addAll(scopeProblems("rule " + rule.id(), rule.scopes(), catalog));
        return problems;
    }

    private static List<String> scopeProblems(String owner, Map<String, List<String>> scopes, Set<String> catalog) {
        List<String> problems = new ArrayList<>();
        scopes.forEach((name, permissions) -> {
            if (permissions.isEmpty()) {
                problems.add(owner + " scope " + name + " has no permissions");
            }
            unknown(permissions, catalog).forEach(permission -> problems.add(owner + " scope " + name
                    + " has unknown permission " + permission));
        });
        return problems;
    }

    private static List<String> unknown(Collection<String> permissions, Set<String> catalog) {
        return permissions.stream().filter(permission -> !catalog.contains(permission)).toList();
    }

    private static <T> Set<String> duplicates(List<T> items, Function<T, String> id) {
        Set<String> seen = new HashSet<>();
        return items.stream().map(id).filter(value -> !seen.add(value)).collect(Collectors.toSet());
    }
}
