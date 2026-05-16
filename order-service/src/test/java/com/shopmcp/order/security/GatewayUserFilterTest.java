package com.shopmcp.order.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.order.config.WebSupportConfig;
import com.shopmcp.order.exception.ErrorCode;
import com.shopmcp.order.exception.ShopException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@SpringBootTest(classes = GatewayUserFilterTest.TestApplication.class)
@AutoConfigureWebTestClient
class GatewayUserFilterTest {

    private static final String ME_PATH = "/api/samples/me";
    private static final String ORDERS_READ_PATH = "/api/samples/orders-read";
    private static final String INTERNAL_PATH = "/internal/samples";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void resolvesEveryForwardedHeader() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(UserHeaders.USER_ID, "user-1");
        headers.set(UserHeaders.USER_EMAIL, "asha%2Bshop%40example.com");
        headers.set(UserHeaders.USER_NAME, "Asha+R%C3%A3o");
        headers.set(UserHeaders.USER_ROLES, "USER, VENDOR");
        headers.set(UserHeaders.ACCESS_SCOPE, "ALL,USERS");

        Optional<CurrentUser> user = GatewayUserFilter.resolve(headers);

        assertThat(user).hasValueSatisfying(resolved -> {
            assertThat(resolved.userId()).isEqualTo("user-1");
            assertThat(resolved.email()).isEqualTo("asha+shop@example.com");
            assertThat(resolved.name()).isEqualTo("Asha Rão");
            assertThat(resolved.roles()).containsExactlyInAnyOrder("USER", "VENDOR");
            assertThat(resolved.roles()).contains("VENDOR");
            assertThat(resolved.hasScope(AccessScope.ALL)).isTrue();
            assertThat(resolved.hasScope(AccessScope.USERS)).isTrue();
        });
    }

    @Test
    void emptyRolesAndScopesResolveToEmptySets() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(UserHeaders.USER_ID, "user-2");
        headers.set(UserHeaders.USER_ROLES, "");
        headers.set(UserHeaders.ACCESS_SCOPE, " , ");

        Optional<CurrentUser> user = GatewayUserFilter.resolve(headers);

        assertThat(user).hasValueSatisfying(resolved -> {
            assertThat(resolved.email()).isNull();
            assertThat(resolved.name()).isNull();
            assertThat(resolved.roles()).isEmpty();
            assertThat(resolved.scopes()).isEmpty();
        });
    }

    @Test
    void missingOrBlankUserIdIsAnonymous() {
        HttpHeaders blank = new HttpHeaders();
        blank.set(UserHeaders.USER_ID, " ");
        blank.set(UserHeaders.ACCESS_SCOPE, "ALL");

        assertThat(GatewayUserFilter.resolve(new HttpHeaders())).isEmpty();
        assertThat(GatewayUserFilter.resolve(blank)).isEmpty();
    }

    @Test
    void adminRoleCarriesNoImplicitScopes() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(UserHeaders.USER_ID, "admin-1");
        headers.set(UserHeaders.USER_ROLES, "USER,ADMIN");

        assertThat(GatewayUserFilter.resolve(headers)).hasValueSatisfying(user -> {
            assertThat(user.roles()).contains("ADMIN");
            assertThat(user.scopes()).isEmpty();
        });
    }

    @Test
    void forwardedHeadersBecomeTheCurrentUser() {
        webTestClient.get().uri(ME_PATH)
                .header(UserHeaders.USER_ID, "user-1")
                .header(UserHeaders.USER_EMAIL, "asha%40example.com")
                .header(UserHeaders.USER_NAME, "Asha%20Rao")
                .header(UserHeaders.USER_ROLES, "USER")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user-1")
                .jsonPath("$.email").isEqualTo("asha@example.com")
                .jsonPath("$.name").isEqualTo("Asha Rao")
                .jsonPath("$.roles[0]").isEqualTo("USER");
    }

    @Test
    void missingUserIdIsUnauthorizedOnAProtectedEndpoint() {
        webTestClient.get().uri(ME_PATH)
                .header(UserHeaders.USER_ROLES, "ADMIN")
                .header(UserHeaders.ACCESS_SCOPE, "ALL")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void scopeHeaderGrantsAccess() {
        webTestClient.get().uri(ORDERS_READ_PATH)
                .header(UserHeaders.USER_ID, "user-1")
                .header(UserHeaders.ACCESS_SCOPE, "ALL")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("allowed");
    }

    @Test
    void missingScopeIsForbidden() {
        webTestClient.get().uri(ORDERS_READ_PATH)
                .header(UserHeaders.USER_ID, "user-1")
                .header(UserHeaders.ACCESS_SCOPE, "USERS")
                .exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
    }

    @Test
    void internalEndpointsNeedNoToken() {
        webTestClient.get().uri(INTERNAL_PATH)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("internal-ok");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({WebSupportConfig.class, SecuritySupportConfig.class, TestApplication.SampleController.class})
    static class TestApplication {

        @RestController
        static class SampleController {

            private final CurrentUserResolver resolver;

            SampleController(CurrentUserResolver resolver) {
                this.resolver = resolver;
            }

            @GetMapping(ME_PATH)
            Mono<CurrentUser> me() {
                return resolver.currentUser();
            }

            @GetMapping(ORDERS_READ_PATH)
            Mono<String> ordersRead() {
                return resolver.currentUser()
                        .map(user -> user.hasScope(AccessScope.ALL))
                        .flatMap(granted -> granted
                                ? Mono.just("allowed")
                                : Mono.error(new ShopException(ErrorCode.FORBIDDEN, "Not allowed.")));
            }

            @GetMapping(INTERNAL_PATH)
            Mono<String> internal() {
                return Mono.just("internal-ok");
            }
        }
    }
}
