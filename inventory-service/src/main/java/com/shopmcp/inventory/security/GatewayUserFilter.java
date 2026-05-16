package com.shopmcp.inventory.security;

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
        return currentUser(exchange.getRequest().getHeaders())
                .map(user -> chain.filter(exchange)
                        .contextWrite(context -> CurrentUserResolver.withUser(context, user)))
                .orElseGet(() -> chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    public static Optional<CurrentUser> currentUser(HttpHeaders headers) {
        return Optional.ofNullable(headers.getFirst(InternalHeaders.USER_ID))
                .map(String::trim)
                .filter(userId -> !userId.isEmpty())
                .map(userId -> new CurrentUser(userId,
                        decoded(headers, InternalHeaders.USER_EMAIL).orElse(null),
                        decoded(headers, InternalHeaders.USER_NAME).orElse(null),
                        parseList(headers.getFirst(InternalHeaders.USER_ROLES)),
                        parseList(headers.getFirst(InternalHeaders.ACCESS_SCOPE))));
    }

    public static Set<String> parseList(String header) {
        return Optional.ofNullable(header).stream()
                .flatMap(value -> Arrays.stream(value.split(SEPARATOR)))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Optional<String> decoded(HttpHeaders headers, String name) {
        return Optional.ofNullable(headers.getFirst(name))
                .map(GatewayUserFilter::decode)
                .filter(value -> !value.isBlank());
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformed) {
            return value;
        }
    }
}
