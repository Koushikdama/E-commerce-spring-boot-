package com.shopmcp.cart.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.cart.config.WebSupportConfig;
import com.shopmcp.cart.exception.ErrorCode;
import com.shopmcp.cart.exception.ShopException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@SpringBootTest(classes = GatewayUserFilterTest.TestApplication.class)
@AutoConfigureWebTestClient
class GatewayUserFilterTest {

    private static final String USER_ID = "3f2b8c1e-5d4a-4e7b-9a10-6c2d8e4f1a22";
    private static final String ME_PATH = "/api/samples/me";
    private static final String ORDERS_PATH = "/api/samples/orders";
    private static final String OPEN_PATH = "/api/samples/open";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void gatewayHeadersBecomeTheCurrentUser() {
        webTestClient.get().uri(ME_PATH)
                .headers(GatewayUserHeaders.user(USER_ID, List.of("USER", "VENDOR"), List.of("ALL", "STORE")))
                .headers(GatewayUserHeaders.profile("asha+shop@example.com", "Asha Rāo Kumar"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(USER_ID)
                .jsonPath("$.email").isEqualTo("asha+shop@example.com")
                .jsonPath("$.name").isEqualTo("Asha Rāo Kumar")
                .jsonPath("$.roles").isEqualTo(List.of("USER", "VENDOR"))
                .jsonPath("$.scopes").isEqualTo(List.of("ALL", "STORE"));
    }

    @Test
    void emptyRolesAndScopesMeanNone() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ID, USER_ID)
                .header(GatewayHeaders.USER_ROLES, "")
                .header(GatewayHeaders.ACCESS_SCOPE, "")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(USER_ID)
                .jsonPath("$.email").doesNotExist()
                .jsonPath("$.name").doesNotExist()
                .jsonPath("$.roles").isEmpty()
                .jsonPath("$.scopes").isEmpty();
    }

    @Test
    void missingUserIdIsAnonymousAndUnauthorized() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ROLES, "ADMIN")
                .header(GatewayHeaders.ACCESS_SCOPE, "STORE")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void anonymousRequestsStillReachOpenEndpoints() {
        webTestClient.get().uri(OPEN_PATH)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("anonymous");
    }

    @Test
    void forwardedScopeGrantsAccess() {
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayUserHeaders.user(USER_ID, List.of("USER"), List.of(" STORE ", "ALL")))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("orders");
    }

    @Test
    void missingScopeIsForbidden() {
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayUserHeaders.user(USER_ID, List.of("USER"), List.of("ALL")))
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
    }

    @Test
    void malformedEncodingFallsBackToTheRawValue() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(GatewayHeaders.USER_ID, USER_ID);
        headers.set(GatewayHeaders.USER_NAME, "100%");

        Optional<CurrentUser> user = GatewayUserFilter.currentUser(headers);

        assertThat(user).map(CurrentUser::name).contains("100%");
        assertThat(user).map(CurrentUser::roles).contains(Set.of());
    }

    @Test
    void blankUserIdIsAnonymous() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(GatewayHeaders.USER_ID, "   ");

        assertThat(GatewayUserFilter.currentUser(headers)).isEmpty();
    }

    record UserView(String userId, String email, String name, List<String> roles, List<String> scopes) {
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
            Mono<UserView> me() {
                return resolver.currentUser().map(user -> new UserView(
                        user.userId(), user.email(), user.name(), sorted(user.roles()), sorted(user.scopes())));
            }

            @GetMapping(ORDERS_PATH)
            Mono<String> orders() {
                return resolver.hasScope(AccessScope.STORE)
                        .filter(Boolean::booleanValue)
                        .map(granted -> "orders")
                        .switchIfEmpty(Mono.error(() -> new ShopException(ErrorCode.FORBIDDEN, "Not allowed.")));
            }

            @GetMapping(OPEN_PATH)
            Mono<String> open() {
                return resolver.optionalCurrentUser().map(CurrentUser::userId).defaultIfEmpty("anonymous");
            }

            private static List<String> sorted(Set<String> values) {
                return values.stream().sorted().toList();
            }
        }
    }
}
