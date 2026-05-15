package com.shopmcp.vendor.support;

import com.shopmcp.vendor.security.InternalHeaders;
import com.shopmcp.vendor.security.AccessScope;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;

public final class GatewayHeaders {

    public static final String CUSTOM_ROLE = "VENDOR_MANAGER";

    private GatewayHeaders() {
    }

    public static Consumer<HttpHeaders> user(String userId, AccessScope... scopes) {
        return caller(userId, List.of("USER"), scopes);
    }

    public static Consumer<HttpHeaders> vendor(String userId, AccessScope... scopes) {
        return caller(userId, List.of("USER", "VENDOR"), scopes);
    }

    public static Consumer<HttpHeaders> admin(String userId, AccessScope... scopes) {
        return caller(userId, List.of("USER", "ADMIN"), scopes);
    }

    public static Consumer<HttpHeaders> staff(String userId, AccessScope... scopes) {
        return caller(userId, List.of("USER", CUSTOM_ROLE), scopes);
    }

    public static Consumer<HttpHeaders> scopes(AccessScope... scopes) {
        return headers -> headers.set(InternalHeaders.ACCESS_SCOPE, join(scopes));
    }

    private static Consumer<HttpHeaders> caller(String userId, List<String> roles, AccessScope... scopes) {
        return headers -> {
            headers.set(InternalHeaders.USER_ID, userId);
            headers.set(InternalHeaders.USER_ROLES, String.join(",", roles));
            headers.set(InternalHeaders.ACCESS_SCOPE, join(scopes));
        };
    }

    private static String join(AccessScope... scopes) {
        return Arrays.stream(scopes).map(AccessScope::name).collect(Collectors.joining(","));
    }
}
