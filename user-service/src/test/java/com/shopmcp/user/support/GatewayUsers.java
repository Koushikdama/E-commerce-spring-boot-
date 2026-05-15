package com.shopmcp.user.support;

import com.shopmcp.user.security.GatewayHeaders;
import com.shopmcp.user.security.SystemRole;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;

public final class GatewayUsers {

    private static final String SEPARATOR = ",";

    private GatewayUsers() {
    }

    public static Consumer<HttpHeaders> user(String userId) {
        return headers(userId, List.of(SystemRole.USER.name()));
    }

    public static Consumer<HttpHeaders> admin(String userId) {
        return headers(userId, List.of(SystemRole.USER.name(), SystemRole.ADMIN.name()));
    }

    public static Consumer<HttpHeaders> staff(String userId, String role) {
        return headers(userId, List.of(SystemRole.USER.name(), role));
    }

    public static Consumer<HttpHeaders> headers(String userId, List<String> roles) {
        return headers -> {
            headers.set(GatewayHeaders.USER_ID, userId);
            headers.set(GatewayHeaders.USER_EMAIL, encoded(userId + "@example.com"));
            headers.set(GatewayHeaders.USER_ROLES, String.join(SEPARATOR, roles));
        };
    }

    public static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
