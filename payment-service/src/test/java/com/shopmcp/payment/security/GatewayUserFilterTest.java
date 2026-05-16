package com.shopmcp.payment.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.payment.GatewayUsers;
import com.shopmcp.payment.exception.ErrorCode;
import com.shopmcp.payment.exception.ShopException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class GatewayUserFilterTest {

    private static final String USER_ID = "3f2b8c1e-5d4a-4e7b-9a10-6c2d8e4f1a22";

    private final GatewayUserFilter filter = new GatewayUserFilter();
    private final CurrentUserResolver resolver = new CurrentUserResolver();

    @Test
    void headersBecomeTheCurrentUserWithDecodedProfile() {
        Consumer<HttpHeaders> headers = GatewayUsers.headers(USER_ID, List.of("USER", " VENDOR "),
                List.of("ALL", " STORE "))
                .andThen(GatewayUsers.profile("asha+shop@example.com", "Asha Rāo"));

        CurrentUser user = resolve(headers).orElseThrow();

        assertThat(user.userId()).isEqualTo(USER_ID);
        assertThat(user.email()).isEqualTo("asha+shop@example.com");
        assertThat(user.name()).isEqualTo("Asha Rāo");
        assertThat(user.roles()).containsExactlyInAnyOrder("USER", "VENDOR");
        assertThat(user.scopes()).containsExactlyInAnyOrder("ALL", "STORE");
        assertThat(user.hasScope(AccessScope.ALL)).isTrue();
    }

    @Test
    void emptyRolesAndScopesMeanNoProfile() {
        Consumer<HttpHeaders> headers = GatewayUsers.headers(USER_ID, List.of(), List.of());

        CurrentUser user = resolve(headers).orElseThrow();

        assertThat(user.roles()).isEmpty();
        assertThat(user.scopes()).isEmpty();
        assertThat(user.email()).isNull();
        assertThat(user.name()).isNull();
        assertThat(user.hasScope(AccessScope.ALL)).isFalse();
    }

    @Test
    void adminRoleCarriesNoImplicitScope() {
        CurrentUser user = resolve(GatewayUsers.headers(USER_ID, List.of("USER", "ADMIN"), List.of()))
                .orElseThrow();

        assertThat(user.roles()).contains("ADMIN");
        assertThat(user.hasScope(AccessScope.ALL)).isFalse();
    }

    @Test
    void missingUserIdIsAnonymousEvenWithAScope() {
        Consumer<HttpHeaders> headers = h -> {
            h.set(GatewayHeaders.USER_ROLES, "ADMIN");
            h.set(GatewayHeaders.ACCESS_SCOPE, "ALL");
        };

        assertThat(resolve(headers)).isEmpty();
    }

    @Test
    void blankUserIdIsAnonymous() {
        assertThat(resolve(h -> h.set(GatewayHeaders.USER_ID, "  "))).isEmpty();
    }

    @Test
    void currentUserIsUnauthorizedWithoutAUserId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/payments"));
        AtomicReference<Throwable> failure = new AtomicReference<>();

        StepVerifier.create(filter.filter(exchange, ignored -> resolver.currentUser()
                        .doOnError(failure::set)
                        .onErrorResume(error -> Mono.empty())
                        .then()))
                .verifyComplete();

        assertThat(failure.get()).isInstanceOfSatisfying(ShopException.class,
                error -> assertThat(error.getCode()).isEqualTo(ErrorCode.UNAUTHORIZED.name()));
    }

    @Test
    void scopesComeFromTheGatewayHeader() {
        assertThat(resolve(GatewayUsers.user(USER_ID, "ALL")).orElseThrow().hasScope(AccessScope.ALL)).isTrue();
        assertThat(resolve(GatewayUsers.user(USER_ID, "STORE")).orElseThrow().hasScope(AccessScope.ALL)).isFalse();
        assertThat(resolve(GatewayUsers.user(USER_ID, "ALL")).orElseThrow().userId()).isEqualTo(USER_ID);
    }

    private Optional<CurrentUser> resolve(Consumer<HttpHeaders> headers) {
        return run(headers, resolver.optionalCurrentUser());
    }

    private <T> Optional<T> run(Consumer<HttpHeaders> headers, Mono<T> probe) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/payments");
        HttpHeaders values = new HttpHeaders();
        headers.accept(values);
        request.headers(values);
        AtomicReference<T> seen = new AtomicReference<>();
        StepVerifier.create(filter.filter(MockServerWebExchange.from(request),
                        ignored -> probe.doOnNext(seen::set).then()))
                .verifyComplete();
        return Optional.ofNullable(seen.get());
    }
}
