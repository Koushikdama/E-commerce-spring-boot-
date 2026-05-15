package com.shopmcp.user.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.user.config.WebSupportConfig;
import com.shopmcp.user.exception.ErrorCode;
import com.shopmcp.user.exception.ShopException;
import com.shopmcp.user.support.GatewayUsers;
import java.util.List;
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

    private static final String ME_PATH = "/samples/me";
    private static final String ORDERS_PATH = "/samples/orders";
    private static final String PROBLEM_CODE = "$.code";
    private static final String SUPPORT_AGENT = "SUPPORT_AGENT";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void headersBecomeTheCurrentUser() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ID, "user-1")
                .header(GatewayHeaders.USER_EMAIL, GatewayUsers.encoded("asha+shop@example.com"))
                .header(GatewayHeaders.USER_NAME, GatewayUsers.encoded("Asha Rāo"))
                .header(GatewayHeaders.USER_ROLES, "USER, VENDOR")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user-1")
                .jsonPath("$.email").isEqualTo("asha+shop@example.com")
                .jsonPath("$.name").isEqualTo("Asha Rāo")
                .jsonPath("$.roles").isEqualTo(List.of("USER", "VENDOR"));
    }

    @Test
    void emptyRolesAreAnEmptySet() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ID, "user-2")
                .header(GatewayHeaders.USER_ROLES, "")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user-2")
                .jsonPath("$.email").doesNotExist()
                .jsonPath("$.name").doesNotExist()
                .jsonPath("$.roles").isEmpty();
    }

    @Test
    void missingUserIdIsAnonymous() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ROLES, "ADMIN")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath(PROBLEM_CODE).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void blankUserIdIsAnonymous() {
        webTestClient.get().uri(ME_PATH)
                .header(GatewayHeaders.USER_ID, "  ")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath(PROBLEM_CODE).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void rolesHeaderDrivesTheDecision() {
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayUsers.staff("staff-1", "SUPPORT_AGENT"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("orders-ok");
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayUsers.user("user-1"))
                .exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath(PROBLEM_CODE).isEqualTo("FORBIDDEN");
    }

    @Test
    void currentUserIsParsedFromHeaders() {
        HttpHeaders headers = new HttpHeaders();
        GatewayUsers.headers("user-3", List.of("USER")).accept(headers);
        headers.set(GatewayHeaders.USER_NAME, "100%");

        Optional<CurrentUser> user = GatewayUserFilter.currentUser(headers);

        assertThat(user).hasValueSatisfying(current -> {
            assertThat(current.userId()).isEqualTo("user-3");
            assertThat(current.email()).isEqualTo("user-3@example.com");
            assertThat(current.name()).isEqualTo("100%");
            assertThat(current.roles()).containsExactly("USER");
        });
        assertThat(GatewayUserFilter.currentUser(new HttpHeaders())).isEmpty();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({WebSupportConfig.class, SecuritySupportConfig.class, TestApplication.SampleController.class})
    static class TestApplication {

        @RestController
        static class SampleController {

            private final CurrentUserResolver currentUserResolver;

            SampleController(CurrentUserResolver currentUserResolver) {
                this.currentUserResolver = currentUserResolver;
            }

            @GetMapping(ME_PATH)
            Mono<CurrentUserView> me() {
                return currentUserResolver.currentUser().map(CurrentUserView::of);
            }

            @GetMapping(ORDERS_PATH)
            Mono<String> orders() {
                return currentUserResolver.currentUser()
                        .map(user -> user.roles().contains(SUPPORT_AGENT))
                        .flatMap(allowed -> allowed
                                ? Mono.just("orders-ok")
                                : Mono.error(new ShopException(ErrorCode.FORBIDDEN, "Missing role.")));
            }
        }

        record CurrentUserView(String userId, String email, String name, List<String> roles) {

            static CurrentUserView of(CurrentUser user) {
                return new CurrentUserView(user.userId(), user.email(), user.name(),
                        user.roles().stream().sorted().toList());
            }
        }
    }
}
