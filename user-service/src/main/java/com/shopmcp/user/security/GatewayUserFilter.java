package com.shopmcp.user.security;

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
        return Optional.ofNullable(headers.getFirst(GatewayHeaders.USER_ID))
                .map(String::trim)
                .filter(userId -> !userId.isEmpty())
                .map(userId -> new CurrentUser(userId,
                        decoded(headers.getFirst(GatewayHeaders.USER_EMAIL)).orElse(null),
                        decoded(headers.getFirst(GatewayHeaders.USER_NAME)).orElse(null),
                        split(headers.getFirst(GatewayHeaders.USER_ROLES))));
    }

    private static Optional<String> decoded(String value) {
        return Optional.ofNullable(value)
                .filter(raw -> !raw.isBlank())
                .map(GatewayUserFilter::urlDecode);
    }

    private static String urlDecode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformed) {
            return value;
        }
    }

    private static Set<String> split(String header) {
        if (header == null || header.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(header.split(SEPARATOR))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
