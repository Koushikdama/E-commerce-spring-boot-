package com.shopmcp.vendor.security;

import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

public final class GatewayScopes {

    private static final String CONTEXT_KEY = GatewayScopes.class.getName();

    private GatewayScopes() {
    }

    public static Context withScopes(Context context, Set<String> scopes) {
        return context.put(CONTEXT_KEY, Set.copyOf(scopes));
    }

    public static Mono<Set<String>> current() {
        return Mono.deferContextual(context -> Mono.just(context.<Set<String>>getOrDefault(CONTEXT_KEY, Set.of())));
    }
}
