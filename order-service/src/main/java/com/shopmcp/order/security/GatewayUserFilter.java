package com.shopmcp.order.security;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public class GatewayUserFilter implements WebFilter, Ordered {

    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 20;
    private static final String SEPARATOR = ",";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return resolve(exchange.getRequest().getHeaders())
                .map(user -> chain.filter(exchange)
                        .contextWrite(context -> CurrentUserResolver.withUser(context, user)))
                .orElseGet(() -> chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    public static Optional<CurrentUser> resolve(HttpHeaders headers) {
        String userId = headers.getFirst(UserHeaders.USER_ID);
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(userId.trim(),
                decoded(headers.getFirst(UserHeaders.USER_EMAIL)).orElse(null),
                decoded(headers.getFirst(UserHeaders.USER_NAME)).orElse(null),
                list(headers.getFirst(UserHeaders.USER_ROLES)),
                list(headers.getFirst(UserHeaders.ACCESS_SCOPE))));
    }

    static Set<String> list(String header) {
        if (header == null || header.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(header.split(SEPARATOR))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Optional<String> decoded(String header) {
        return Optional.ofNullable(header)
                .filter(value -> !value.isBlank())
                .map(value -> URLDecoder.decode(value, StandardCharsets.UTF_8));
    }
}
