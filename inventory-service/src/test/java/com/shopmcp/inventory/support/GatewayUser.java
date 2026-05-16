package com.shopmcp.inventory.support;

import com.shopmcp.inventory.security.InternalHeaders;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;

public final class GatewayUser {

    private static final List<String> VENDOR_ROLES = List.of("USER", "VENDOR");
    private static final List<String> STAFF_ROLES = List.of("USER", "SUPPORT_AGENT");
    private static final List<String> ADMIN_ROLES = List.of("USER", "ADMIN");

    private GatewayUser() {
    }

    public static Consumer<HttpHeaders> vendor(String userId, String scopes) {
        return headers(userId, VENDOR_ROLES, scopes);
    }

    public static Consumer<HttpHeaders> staff(String userId, String scopes) {
        return headers(userId, STAFF_ROLES, scopes);
    }

    public static Consumer<HttpHeaders> admin(String userId, String scopes) {
        return headers(userId, ADMIN_ROLES, scopes);
    }

    public static Consumer<HttpHeaders> headers(String userId, List<String> roles, String scopes) {
        return headers -> {
            headers.set(InternalHeaders.USER_ID, userId);
            headers.set(InternalHeaders.USER_ROLES, String.join(",", roles));
            headers.set(InternalHeaders.ACCESS_SCOPE, scopes);
        };
    }

    public static Consumer<HttpHeaders> profile(String email, String name) {
        return headers -> {
            headers.set(InternalHeaders.USER_EMAIL, encode(email));
            headers.set(InternalHeaders.USER_NAME, encode(name));
        };
    }

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
