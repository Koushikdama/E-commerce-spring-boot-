package com.shopmcp.gateway.config;

import java.time.Duration;
import java.util.Map;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.Buildable;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.BooleanSpec;
import org.springframework.cloud.gateway.route.builder.PredicateSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.route.builder.UriSpec;
import org.springframework.cloud.gateway.support.RouteMetadataUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

@Configuration(proxyBeanMethods = false)
public class RouteConfig {

    private final RouteProperties routes;

    public RouteConfig(RouteProperties routes) {
        this.routes = routes;
    }

    @Bean
    RouteLocator shopRoutes(RouteLocatorBuilder builder, GatewayProperties properties) {
        GatewayProperties.ServiceUrls urls = properties.services();
        RouteLocatorBuilder.Builder locator = builder.routes()
                .route("products-long", route -> longRunning(route.path("/api/products/bulk/**"),
                        "product-service", urls.productService()))
                .route("inventory-long", route -> longRunning(route.path("/api/inventory/bulk/**",
                        "/api/inventory/export"), "inventory-service", urls.inventoryService()))
                .route("orders-long", route -> longRunning(route.path("/api/orders/export",
                        "/api/fulfilments/export", "/api/payouts/export", "/api/payouts/earnings/export"),
                        "order-service", urls.orderService()))
                .route("payments-long", route -> longRunning(route.path("/api/payments/export"),
                        "payment-service", urls.paymentService()))
                .route("users", route -> standard(route.path("/api/users", "/api/users/**", "/api/roles",
                        "/api/roles/**", "/api/permissions")
                        .filters(filters -> protect(filters, "user-service")),
                        urls.userService(), routes.writeTimeout()))
                .route("vendors", route -> standard(route.path("/api/vendors", "/api/vendors/**")
                        .filters(filters -> protect(filters, "vendor-service")),
                        urls.vendorService(), routes.writeTimeout()))
                .route("product-images", route -> standard(route.path("/api/products/*/images",
                        "/api/products/*/images/**")
                        .filters(filters -> protect(filters, "product-service")
                                .setRequestSize(routes.maxImageRequestSize())),
                        urls.productService(), routes.imageTimeout()))
                .route("products", route -> standard(route.path("/api/products", "/api/products/**",
                        "/api/categories", "/api/categories/**", "/api/reviews", "/api/reviews/**", "/api/wishlist",
                        "/api/wishlist/**")
                        .filters(filters -> protect(filters, "product-service")),
                        urls.productService(), routes.writeTimeout()))
                .route("inventory", route -> standard(route.path("/api/inventory", "/api/inventory/**")
                        .filters(filters -> protect(filters, "inventory-service")), urls.inventoryService(),
                        routes.writeTimeout()))
                .route("cart", route -> standard(route.path("/api/cart/**")
                        .filters(filters -> protect(filters, "cart-service")),
                        urls.cartService(), routes.writeTimeout()))
                .route("orders", route -> standard(route.path("/api/orders", "/api/orders/**",
                        "/api/fulfilments", "/api/fulfilments/**", "/api/dashboard/**", "/api/returns",
                        "/api/returns/**", "/api/coupons", "/api/coupons/**",
                        "/api/payouts", "/api/payouts/**", "/api/support/**")
                        .filters(filters -> protect(filters, "order-service")),
                        urls.orderService(), routes.orderTimeout()))
                .route("payments", route -> standard(route.path("/api/payments", "/api/payments/**")
                        .filters(filters -> protect(filters, "payment-service")), urls.paymentService(),
                        routes.defaultTimeout()))
                .route("notifications", route -> standard(route.path("/api/notifications/**")
                        .filters(filters -> protect(filters, "notification-service")), urls.notificationService(),
                        routes.defaultTimeout()));
        serviceApiDocs(urls).forEach((service, uri) ->
                locator.route(ApiDocsRoutes.routeId(service), route -> apiDocs(route, service, uri)));
        return locator.build();
    }

    private Buildable<Route> longRunning(BooleanSpec route, String service, String uri) {
        return standard(route.filters(filters -> filters.circuitBreaker(config -> config
                .setName(service + CircuitBreakerConfiguration.LONG_SUFFIX)
                .setFallbackUri("forward:/fallback/" + service))), uri, routes.longTimeout());
    }

    private Buildable<Route> standard(UriSpec spec, String uri, Duration timeout) {
        return spec.metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, timeout.toMillis())
                .metadata(RouteMetadataUtils.CONNECT_TIMEOUT_ATTR, routes.connectTimeout().toMillis())
                .uri(uri);
    }

    private static Map<String, String> serviceApiDocs(GatewayProperties.ServiceUrls urls) {
        return Map.of("user-service", urls.userService(), "vendor-service", urls.vendorService(),
                "product-service", urls.productService(), "inventory-service", urls.inventoryService(),
                "cart-service", urls.cartService(), "order-service", urls.orderService(),
                "payment-service", urls.paymentService(), "notification-service", urls.notificationService());
    }

    private Buildable<Route> apiDocs(PredicateSpec route, String service, String uri) {
        return standard(route.path(ApiDocsRoutes.docsPath(service))
                .filters(filters -> filters.setPath(ApiDocsRoutes.SERVICE_API_DOCS_PATH).preserveHostHeader()),
                uri, routes.defaultTimeout());
    }

    private GatewayFilterSpec protect(GatewayFilterSpec filters, String service) {
        return filters
                .circuitBreaker(config -> config.setName(service).setFallbackUri("forward:/fallback/" + service))
                .retry(config -> config.setRetries(routes.getRetries())
                        .setMethods(HttpMethod.GET)
                        .setStatuses(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE,
                                HttpStatus.GATEWAY_TIMEOUT));
    }
}
