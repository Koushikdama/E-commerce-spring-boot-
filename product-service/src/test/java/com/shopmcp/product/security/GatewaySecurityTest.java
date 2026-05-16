package com.shopmcp.product.security;

import com.shopmcp.product.config.WebSupportConfig;
import com.shopmcp.product.exception.ErrorCode;
import com.shopmcp.product.exception.ShopException;
import com.shopmcp.product.support.GatewayRequests;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@SpringBootTest(classes = GatewaySecurityTest.TestApplication.class)
@AutoConfigureWebTestClient
class GatewaySecurityTest {

    private static final String ME_PATH = "/api/samples/me";
    private static final String MODERATE_PATH = "/api/samples/moderate";
    private static final String CODE = "$.code";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void gatewayHeadersIdentifyTheCaller() {
        webTestClient.get().uri(ME_PATH)
                .headers(GatewayRequests.user("user-1", "USER")
                        .andThen(GatewayRequests.profile("asha@example.com", "Asha Rao")))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("user-1|asha@example.com|Asha Rao");
    }

    @Test
    void missingUserIdIsUnauthorized() {
        webTestClient.get().uri(ME_PATH)
                .headers(GatewayRequests.scopes("ALL"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath(CODE).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void forwardedScopeAllowsTheAction() {
        webTestClient.get().uri(MODERATE_PATH)
                .headers(GatewayRequests.user("staff-1", "USER")
                        .andThen(GatewayRequests.scopes("STORE", "ALL")))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("moderated");
    }

    @Test
    void missingScopeIsForbidden() {
        webTestClient.get().uri(MODERATE_PATH)
                .headers(GatewayRequests.user("staff-1", "USER").andThen(GatewayRequests.scopes("STORE")))
                .exchange()
                .expectStatus().isForbidden()
                .expectBody()
                .jsonPath(CODE).isEqualTo("FORBIDDEN");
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
            Mono<String> me() {
                return currentUserResolver.currentUser()
                        .map(user -> String.join("|", user.userId(), user.email(), user.name()));
            }

            @GetMapping(MODERATE_PATH)
            Mono<String> moderate() {
                return currentUserResolver.currentUser()
                        .filter(user -> user.hasScope(AccessScope.ALL))
                        .switchIfEmpty(Mono.error(() -> new ShopException(ErrorCode.FORBIDDEN, "Not allowed.")))
                        .map(user -> "moderated");
            }
        }
    }
}
