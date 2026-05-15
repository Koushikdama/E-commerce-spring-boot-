package com.shopmcp.vendor.security;

import com.shopmcp.vendor.exception.ErrorCode;
import com.shopmcp.vendor.exception.ShopException;
import java.util.Optional;
import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;
import reactor.util.context.ContextView;

public class CurrentUserResolver {

    public static Context withUser(Context context, CurrentUser user) {
        return context.put(CurrentUser.class, user);
    }

    public static Optional<CurrentUser> from(ContextView context) {
        return context.getOrEmpty(CurrentUser.class);
    }

    public Mono<CurrentUser> currentUser() {
        return optionalCurrentUser()
                .switchIfEmpty(Mono.error(() -> new ShopException(ErrorCode.UNAUTHORIZED, "Authentication is required.")));
    }

    public Mono<CurrentUser> optionalCurrentUser() {
        return Mono.deferContextual(context -> Mono.justOrEmpty(from(context)));
    }

    public Mono<Set<String>> scopes() {
        return GatewayScopes.current();
    }

    public Mono<Boolean> hasScope(AccessScope scope) {
        return scopes().map(granted -> granted.contains(scope.name()));
    }
}
