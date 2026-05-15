package com.shopmcp.cart.security;

import com.shopmcp.cart.exception.ErrorCode;
import com.shopmcp.cart.exception.ShopException;
import java.util.Optional;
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

    public Mono<String> currentUserId() {
        return currentUser().map(CurrentUser::userId);
    }

    public Mono<Boolean> hasScope(AccessScope scope) {
        return optionalCurrentUser()
                .map(user -> user.hasScope(scope))
                .defaultIfEmpty(false);
    }
}
