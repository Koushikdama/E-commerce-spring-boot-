package com.shopmcp.product.controller;

import com.shopmcp.product.config.PagingProperties;
import com.shopmcp.product.web.Paging;
import com.shopmcp.product.client.InternalClientConfig;
import com.shopmcp.product.config.ProductProperties;
import com.shopmcp.product.config.WebSupportConfig;
import com.shopmcp.product.security.SecuritySupportConfig;
import com.shopmcp.product.service.BackInStockService;
import com.shopmcp.product.service.BulkPriceService;
import com.shopmcp.product.service.CatalogViewerResolver;
import com.shopmcp.product.service.CategoryService;
import com.shopmcp.product.service.InternalProductService;
import com.shopmcp.product.service.ProductImageService;
import com.shopmcp.product.service.ProductManagementService;
import com.shopmcp.product.service.ProductQueryService;
import com.shopmcp.product.service.ReviewModerationService;
import com.shopmcp.product.service.ReviewService;
import com.shopmcp.product.service.VendorContextService;
import com.shopmcp.product.service.WishlistService;
import com.shopmcp.product.support.GatewayRequests;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.reactive.server.WebTestClientConfigurer;

@WebFluxTest(controllers = {CategoryController.class, CategoryManagementController.class, ProductController.class,
        ProductManagementController.class, ProductImageController.class, InternalProductController.class,
        ReviewController.class, ReviewModerationController.class, WishlistController.class})
@Import({WebSupportConfig.class, SecuritySupportConfig.class, InternalClientConfig.class,
        CatalogViewerResolver.class, Paging.class})
@EnableConfigurationProperties({ProductProperties.class, PagingProperties.class})
abstract class ControllerTestSupport {

    static final String CODE = "$.code";

    @Autowired
    WebTestClient webTestClient;

    @MockitoBean
    CategoryService categoryService;

    @MockitoBean
    ProductQueryService productQueryService;

    @MockitoBean
    ProductManagementService productManagementService;

    @MockitoBean
    ProductImageService productImageService;

    @MockitoBean
    VendorContextService vendorContextService;

    @MockitoBean
    InternalProductService internalProductService;

    @MockitoBean
    BackInStockService backInStockService;

    @MockitoBean
    ReviewService reviewService;

    @MockitoBean
    ReviewModerationService reviewModerationService;

    @MockitoBean
    WishlistService wishlistService;

    @MockitoBean
    BulkPriceService bulkPriceService;

    static WebTestClientConfigurer asVendor(String userId) {
        return as(GatewayRequests.user(userId, "VENDOR"));
    }

    static WebTestClientConfigurer asStaff() {
        return as(GatewayRequests.user("staff-1", "USER"));
    }

    static Consumer<HttpHeaders> gateway(String... scopes) {
        return GatewayRequests.scopes(scopes);
    }

    private static WebTestClientConfigurer as(Consumer<HttpHeaders> identity) {
        return (builder, httpHandlerBuilder, connector) -> builder.defaultHeaders(identity);
    }
}
