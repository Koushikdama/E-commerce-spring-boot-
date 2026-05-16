package com.shopmcp.inventory.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.inventory.exception.ShopException;
import com.shopmcp.inventory.support.GatewayUser;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.test.StepVerifier;

class GatewayUserFilterTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final String USER_ID = "user-1";

    private final GatewayUserFilter filter = new GatewayUserFilter();
    private final CurrentUserResolver resolver = new CurrentUserResolver();

    @Test
    void headersBecomeTheCurrentUser() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.USER_ID, USER_ID)
                .header(InternalHeaders.USER_EMAIL, GatewayUser.encode("asha+shop@example.com"))
                .header(InternalHeaders.USER_NAME, GatewayUser.encode("Asha Rāo, Jr."))
                .header(InternalHeaders.USER_ROLES, "USER, VENDOR")
                .header(InternalHeaders.ACCESS_SCOPE, "STORE,ALL")
                .build();

        CurrentUser user = userFor(request).orElseThrow();

        assertThat(user.userId()).isEqualTo(USER_ID);
        assertThat(user.email()).isEqualTo("asha+shop@example.com");
        assertThat(user.name()).isEqualTo("Asha Rāo, Jr.");
        assertThat(user.roles()).containsExactlyInAnyOrder("USER", "VENDOR");
        assertThat(user.scopes()).containsExactlyInAnyOrder("STORE", "ALL");
        assertThat(user.hasScope(AccessScope.ALL)).isTrue();
    }

    @Test
    void emptyRolesAndScopesGrantNothing() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.USER_ID, USER_ID)
                .header(InternalHeaders.USER_ROLES, "")
                .header(InternalHeaders.ACCESS_SCOPE, " , ")
                .build();

        CurrentUser user = userFor(request).orElseThrow();

        assertThat(user.email()).isNull();
        assertThat(user.name()).isNull();
        assertThat(user.roles()).isEmpty();
        assertThat(user.scopes()).isEmpty();
    }

    @Test
    void adminRoleCarriesNoImplicitScopes() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.USER_ID, USER_ID)
                .header(InternalHeaders.USER_ROLES, "USER,ADMIN")
                .build();

        CurrentUser user = userFor(request).orElseThrow();

        assertThat(user.roles()).contains("ADMIN");
        assertThat(user.hasScope(AccessScope.ALL)).isFalse();
    }

    @Test
    void missingOrBlankUserIdIsAnonymous() {
        MockServerHttpRequest missing = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.ACCESS_SCOPE, "ALL")
                .header(InternalHeaders.USER_ROLES, "ADMIN")
                .build();
        MockServerHttpRequest blank = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.USER_ID, "  ")
                .header(InternalHeaders.ACCESS_SCOPE, "ALL")
                .build();

        assertThat(userFor(missing)).isEmpty();
        assertThat(userFor(blank)).isEmpty();
    }

    @Test
    void resolverReadsTheUserAndScopesFromTheFilter() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.USER_ID, USER_ID)
                .header(InternalHeaders.ACCESS_SCOPE, "ALL")
                .build();
        AtomicReference<String> userId = new AtomicReference<>();
        AtomicReference<Boolean> canRead = new AtomicReference<>();
        AtomicReference<Boolean> ownsStore = new AtomicReference<>();
        WebFilterChain chain = exchange -> resolver.currentUser()
                .doOnNext(user -> {
                    userId.set(user.userId());
                    canRead.set(user.hasScope(AccessScope.ALL));
                    ownsStore.set(user.hasScope(AccessScope.STORE));
                })
                .then();

        StepVerifier.create(filter.filter(MockServerWebExchange.from(request), chain)).expectComplete().verify(TIMEOUT);

        assertThat(userId.get()).isEqualTo(USER_ID);
        assertThat(canRead.get()).isTrue();
        assertThat(ownsStore.get()).isFalse();
    }

    @Test
    void resolverRejectsAnonymousCallersWithUnauthorized() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(InternalHeaders.ACCESS_SCOPE, "ALL")
                .build();
        AtomicReference<Boolean> signedIn = new AtomicReference<>();
        WebFilterChain chain = exchange -> resolver.optionalCurrentUser().hasElement().doOnNext(signedIn::set)
                .then(resolver.currentUser())
                .then();

        StepVerifier.create(filter.filter(MockServerWebExchange.from(request), chain))
                .expectErrorSatisfies(error -> assertThat(error).isInstanceOfSatisfying(ShopException.class,
                        shop -> {
                            assertThat(shop.getCode()).isEqualTo("UNAUTHORIZED");
                            assertThat(shop.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                        }))
                .verify(TIMEOUT);
        assertThat(signedIn.get()).isFalse();
    }

    private Optional<CurrentUser> userFor(MockServerHttpRequest request) {
        AtomicReference<CurrentUser> seen = new AtomicReference<>();
        WebFilterChain chain = exchange -> resolver.optionalCurrentUser()
                .doOnNext(seen::set)
                .then();

        StepVerifier.create(filter.filter(MockServerWebExchange.from(request), chain)).expectComplete().verify(TIMEOUT);
        return Optional.ofNullable(seen.get());
    }
}
