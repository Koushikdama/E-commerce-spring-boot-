package com.shopmcp.notification.security;

import com.shopmcp.notification.config.WebSupportConfig;
import com.shopmcp.notification.exception.ErrorCode;
import com.shopmcp.notification.exception.ShopException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@SpringBootTest(classes = GatewayUserFilterTest.TestApplication.class)
@AutoConfigureWebTestClient
class GatewayUserFilterTest {

    private static final String ME_PATH = "/api/samples/me";
    private static final String ORDERS_PATH = "/api/samples/orders";
    private static final String USER_ID = "3f2b8c1e-5d4a-4e7b-9a10-6c2d8e4f1a22";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void headersBecomeCurrentUserWithDecodedEmailAndName() {
        webTestClient.get().uri(ME_PATH)
                .headers(GatewayTestHeaders.user(USER_ID, "asha+shop@example.com", "Asha Rao Ñ", "USER, VENDOR"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(USER_ID)
                .jsonPath("$.email").isEqualTo("asha+shop@example.com")
                .jsonPath("$.name").isEqualTo("Asha Rao Ñ")
                .jsonPath("$.roles").isEqualTo("USER,VENDOR")
                .jsonPath("$.vendor").isEqualTo(true);
    }

    @Test
    void emptyRolesMeanNone() {
        webTestClient.get().uri(ME_PATH)
                .headers(GatewayTestHeaders.user(USER_ID, "asha@example.com", "Asha", ""))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(USER_ID)
                .jsonPath("$.roles").isEqualTo("");
    }

    @Test
    void onlyUserIdIsRequired() {
        webTestClient.get().uri(ME_PATH)
                .headers(headers -> headers.set(GatewayHeaders.USER_ID, USER_ID))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(USER_ID)
                .jsonPath("$.email").doesNotExist()
                .jsonPath("$.name").doesNotExist();
    }

    @Test
    void missingUserIdIsAnonymousAndUnauthorized() {
        webTestClient.get().uri(ME_PATH)
                .headers(headers -> headers.set(GatewayHeaders.USER_ROLES, "ADMIN"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void blankUserIdIsAnonymous() {
        webTestClient.get().uri(ME_PATH)
                .headers(headers -> headers.set(GatewayHeaders.USER_ID, "  "))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void roleFromHeaderGrantsAccess() {
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayTestHeaders.user(USER_ID, "asha@example.com", "Asha", "USER, VENDOR"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("orders");
    }

    @Test
    void missingRoleIsForbidden() {
        webTestClient.get().uri(ORDERS_PATH)
                .headers(GatewayTestHeaders.user(USER_ID, "asha@example.com", "Asha", "USER"))
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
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
            Mono<Map<String, Object>> me() {
                return resolver.currentUser().map(SampleController::describe);
            }

            @GetMapping(ORDERS_PATH)
            Mono<String> orders() {
                return resolver.currentUser()
                        .flatMap(user -> user.roles().contains("VENDOR")
                                ? Mono.just("orders")
                                : Mono.error(new ShopException(ErrorCode.FORBIDDEN, "Not allowed.")));
            }

            private static Map<String, Object> describe(CurrentUser user) {
                Map<String, Object> body = new TreeMap<>();
                body.put("userId", user.userId());
                if (user.email() != null) {
                    body.put("email", user.email());
                }
                if (user.name() != null) {
                    body.put("name", user.name());
                }
                body.put("roles", sorted(user.roles().stream().toList()));
                body.put("vendor", user.roles().contains("VENDOR"));
                return body;
            }

            private static String sorted(List<String> values) {
                return String.join(",", values.stream().sorted().toList());
            }
        }
    }
}
