package com.shopmcp.gateway.security;

import com.shopmcp.gateway.access.AccessPolicy;
import com.shopmcp.gateway.access.CompiledRule;
import com.shopmcp.gateway.exception.ErrorCode;
import com.shopmcp.gateway.exception.ProblemDetailFactory;
import com.shopmcp.gateway.exception.ProblemDetailWriter;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public class ProblemDetailAccessDeniedHandler implements ServerAccessDeniedHandler {

    private final ProblemDetailWriter writer;
    private final AccessPolicy policy;

    public ProblemDetailAccessDeniedHandler(ProblemDetailWriter writer, AccessPolicy policy) {
        this.writer = writer;
        this.policy = policy;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException denied) {
        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .map(token -> policy.roles(token.getToken()))
                .defaultIfEmpty(List.of())
                .flatMap(roles -> writer.write(exchange, ProblemDetailFactory.create(exchange, ErrorCode.FORBIDDEN,
                        describeRoles(roles) + describeNeed(requiredPermissions(exchange.getRequest())))));
    }

    private Set<String> requiredPermissions(ServerHttpRequest request) {
        return policy.match(request.getMethod(), request.getPath().pathWithinApplication())
                .map(CompiledRule::anyOf)
                .orElse(Set.of());
    }

    private static String describeRoles(List<String> roles) {
        return switch (roles.size()) {
            case 0 -> "Your account has no role that is allowed to do this operation.";
            case 1 -> "Your role " + roles.getFirst() + " is not allowed to do this operation.";
            default -> "Your roles " + String.join(", ", roles) + " are not allowed to do this operation.";
        };
    }

    private static String describeNeed(Set<String> permissions) {
        return permissions.isEmpty() ? ""
                : " It needs the permission " + String.join(" or ", new TreeSet<>(permissions)) + ".";
    }
}
