package com.shopmcp.payment;

import com.shopmcp.payment.security.GatewayHeaders;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;

public final class GatewayUsers {

    private GatewayUsers() {
    }

    public static Consumer<HttpHeaders> user(String userId, String... scopes) {
        return headers(userId, List.of("USER"), List.of(scopes));
    }

    public static Consumer<HttpHeaders> headers(String userId, List<String> roles, List<String> scopes) {
        return headers -> {
            headers.set(GatewayHeaders.USER_ID, userId);
            headers.set(GatewayHeaders.USER_ROLES, String.join(",", roles));
            headers.set(GatewayHeaders.ACCESS_SCOPE, String.join(",", scopes));
        };
    }

    public static Consumer<HttpHeaders> profile(String email, String name) {
        return headers -> {
            headers.set(GatewayHeaders.USER_EMAIL, URLEncoder.encode(email, StandardCharsets.UTF_8));
            headers.set(GatewayHeaders.USER_NAME, URLEncoder.encode(name, StandardCharsets.UTF_8));
        };
    }
}
