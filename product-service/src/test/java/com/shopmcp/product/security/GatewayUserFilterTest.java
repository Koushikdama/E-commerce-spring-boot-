package com.shopmcp.product.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.test.StepVerifier;

class GatewayUserFilterTest {

    private final GatewayUserFilter filter = new GatewayUserFilter();
    private final CurrentUserResolver resolver = new CurrentUserResolver();

    @Test
    void headersBecomeTheCurrentUser() {
        Captured captured = run(MockServerHttpRequest.get("/api/products")
                .header(GatewayHeaders.USER_ID, "user-1")
                .header(GatewayHeaders.USER_EMAIL, "asha%2Bshop%40example.com")
                .header(GatewayHeaders.USER_NAME, "Asha+K%C3%BCmar")
                .header(GatewayHeaders.USER_ROLES, "USER, VENDOR")
                .header(GatewayHeaders.ACCESS_SCOPE, "ALL, STORE"));

        CurrentUser user = captured.user().orElseThrow();
        assertThat(user.userId()).isEqualTo("user-1");
        assertThat(user.email()).isEqualTo("asha+shop@example.com");
        assertThat(user.name()).isEqualTo("Asha Kümar");
        assertThat(user.roles()).containsExactlyInAnyOrder("USER", "VENDOR");
        assertThat(user.scopes()).containsExactlyInAnyOrder("ALL", "STORE");
        assertThat(user.hasScope(AccessScope.STORE)).isTrue();
    }

    @Test
    void emptyRolesAndScopesMeanNone() {
        Captured captured = run(MockServerHttpRequest.get("/api/products")
                .header(GatewayHeaders.USER_ID, "user-2")
                .header(GatewayHeaders.USER_ROLES, "")
                .header(GatewayHeaders.ACCESS_SCOPE, ""));

        CurrentUser user = captured.user().orElseThrow();
        assertThat(user.email()).isNull();
        assertThat(user.name()).isNull();
        assertThat(user.roles()).isEmpty();
        assertThat(user.scopes()).isEmpty();
    }

    @Test
    void adminRoleCarriesOnlyForwardedScopes() {
        Captured captured = run(MockServerHttpRequest.get("/api/products")
                .header(GatewayHeaders.USER_ID, "admin-1")
                .header(GatewayHeaders.USER_ROLES, "USER,ADMIN"));

        CurrentUser user = captured.user().orElseThrow();
        assertThat(user.roles()).contains("ADMIN");
        assertThat(user.hasScope(AccessScope.ALL)).isFalse();
    }

    @Test
    void missingUserIdIsAnonymous() {
        Captured captured = run(MockServerHttpRequest.get("/api/products")
                .header(GatewayHeaders.USER_ID, " ")
                .header(GatewayHeaders.USER_ROLES, "ADMIN")
                .header(GatewayHeaders.ACCESS_SCOPE, "ALL"));

        assertThat(captured.user()).isEmpty();
    }

    private Captured run(MockServerHttpRequest.BaseBuilder<?> request) {
        AtomicReference<Captured> captured = new AtomicReference<>();
        WebFilterChain chain = exchange -> resolver.optionalCurrentUser()
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .doOnNext(user -> captured.set(new Captured(user)))
                .then();
        StepVerifier.create(filter.filter(MockServerWebExchange.from(request), chain)).verifyComplete();
        return captured.get();
    }

    private record Captured(Optional<CurrentUser> user) {
    }
}
