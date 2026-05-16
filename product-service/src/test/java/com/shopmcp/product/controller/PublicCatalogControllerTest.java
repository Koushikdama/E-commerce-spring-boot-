package com.shopmcp.product.controller;

import static com.shopmcp.product.support.TestData.AUDIO;
import static com.shopmcp.product.support.TestData.ELECTRONICS;
import static com.shopmcp.product.support.TestData.PRODUCT_ID;
import static com.shopmcp.product.support.TestData.USER_A;
import static com.shopmcp.product.support.TestData.VENDOR_A;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shopmcp.product.dto.request.ProductSearchFilters;
import com.shopmcp.product.dto.request.SearchScope;
import com.shopmcp.product.dto.response.AvailabilityResponse;
import com.shopmcp.product.dto.response.CategoryResponse;
import com.shopmcp.product.dto.response.PageResponse;
import com.shopmcp.product.dto.response.ProductSummaryResponse;
import com.shopmcp.product.entity.Product;
import com.shopmcp.product.entity.ProductStatus;
import com.shopmcp.product.exception.CategoryNotFoundException;
import com.shopmcp.product.exception.DownstreamTimeoutException;
import com.shopmcp.product.exception.ProductNotFoundException;
import com.shopmcp.product.exception.VendorNotActiveException;
import com.shopmcp.product.mapper.CategoryMapper;
import com.shopmcp.product.mapper.ProductMapper;
import com.shopmcp.product.service.CatalogViewer;
import com.shopmcp.product.support.TestData;
import com.shopmcp.product.web.PageQuery;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class PublicCatalogControllerTest extends ControllerTestSupport {

    private static final String STORE = "STORE";
    private static final String ALL = "ALL";

    @Test
    void categoryTreeIsPublic() {
        CategoryResponse audio = CategoryMapper.toLeafResponse(TestData.child(AUDIO, ELECTRONICS, "Audio", "audio"));
        when(categoryService.findActiveTree()).thenReturn(Flux.just(audio));

        webTestClient.get().uri("/api/categories")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].slug").isEqualTo("audio");
    }

    @Test
    void unknownCategoryIsNotFound() {
        when(categoryService.findActiveById(AUDIO)).thenReturn(Mono.error(new CategoryNotFoundException(AUDIO)));

        webTestClient.get().uri("/api/categories/{id}", AUDIO)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath(CODE).isEqualTo("CATEGORY_NOT_FOUND");
    }

    @Test
    void malformedCategoryIdIsValidationFailure() {
        webTestClient.get().uri("/api/categories/{id}", "not-a-uuid")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath(CODE).isEqualTo("VALIDATION_FAILED");
        verifyNoInteractions(categoryService);
    }

    @Test
    void searchBindsCriteria() {
        PageQuery pageQuery = new PageQuery(0, 20);
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(PageResponse.of(
                List.of(ProductMapper.toSummary(TestData.product(PRODUCT_ID, VENDOR_A, AUDIO), null, null, null)),
                pageQuery, 1)));

        webTestClient.post().uri("/api/products/search")
                .bodyValue(Map.of("sort", List.of(Map.of("field", "price", "direction", "ASC")),
                        "filters", Map.of("phrase", "earbuds", "categoryId", AUDIO, "minPrice", 100, "maxPrice", 5000)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].id").isEqualTo(PRODUCT_ID)
                .jsonPath("$.content[0].inStock").isEmpty()
                .jsonPath("$.content[0].status").doesNotExist()
                .jsonPath("$.content[0].sku").doesNotExist();
        verify(productQueryService).search(argThat(request -> "earbuds".equals(request.filters().phrase())
                && AUDIO.equals(request.filters().categoryId())
                && "price".equals(request.sort().getFirst().field())),
                eq(CatalogViewer.publicOnly()));
    }

    @Test
    void searchWithProductsReadUsesFullView() {
        Product hidden = TestData.product(PRODUCT_ID, VENDOR_A, AUDIO).withStatus(ProductStatus.INACTIVE,
                TestData.NOW);
        when(productQueryService.search(any(), eq(CatalogViewer.everything()))).thenReturn(Mono.just(PageResponse.of(
                List.of(ProductMapper.toFullSummary(hidden, null, null, null)), new PageQuery(0, 20), 1)));

        webTestClient.mutateWith(asStaff()).post().uri("/api/products/search")
                .bodyValue(Map.of("sort", List.of(Map.of("field", "updatedAt", "direction", "DESC")),
                        "filters", Map.of("status", List.of("INACTIVE"), "vendorId", VENDOR_A)))
                .headers(gateway(ALL))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(1)
                .jsonPath("$.content[0].status").isEqualTo("INACTIVE")
                .jsonPath("$.content[0].vendorId").isEqualTo(VENDOR_A)
                .jsonPath("$.content[0].vendorActive").isEqualTo(true)
                .jsonPath("$.content[0].sku").exists();
        verify(productQueryService).search(argThat(request -> request.filters().status()
                .equals(List.of(ProductStatus.INACTIVE))
                && VENDOR_A.equals(request.filters().vendorId())), eq(CatalogViewer.everything()));
    }

    @Test
    void shoppingStoreManagerIsRecognisedWithoutVendorId() {
        when(vendorContextService.requireApprovedVendor(any()))
                .thenReturn(Mono.just(TestData.vendor(VENDOR_A, USER_A, "APPROVED")));
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.mutateWith(asVendor(USER_A))
                .post().uri("/api/products/search")
                .bodyValue(Map.of())
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(any(), eq(CatalogViewer.owner(VENDOR_A)));
    }

    @Test
    void shopStaysOpenForVendorsWhenVendorServiceIsDown() {
        when(vendorContextService.requireApprovedVendor(any()))
                .thenReturn(Mono.error(new DownstreamTimeoutException("vendor-service", null)));
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.mutateWith(asVendor(USER_A))
                .post().uri("/api/products/search")
                .bodyValue(Map.of())
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(any(), eq(CatalogViewer.publicOnly()));
    }

    @Test
    void visitorsCanSearchWithABody() {
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.post().uri("/api/products/search")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"page\":0,\"size\":10,\"filters\":{\"phrase\":\"earbuds\","
                        + "\"createdFrom\":\"2026-12-01T00:00:00Z\"}}")
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(argThat(request -> request.filters().scope() == SearchScope.CATALOG
                && request.filters().createdFrom() != null && request.size() == 10), eq(CatalogViewer.publicOnly()));
    }

    @Test
    void myStoreSearchNeedsAStore() {
        webTestClient.post().uri("/api/products/search")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"filters\":{\"scope\":\"MY_STORE\"}}")
                .exchange()
                .expectStatus().isUnauthorized();
        webTestClient.mutateWith(asStaff()).post().uri("/api/products/search")
                .headers(gateway(ALL))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"filters\":{\"scope\":\"MY_STORE\"}}")
                .exchange()
                .expectStatus().isForbidden();
        verifyNoInteractions(productQueryService);
    }

    @Test
    void emptyValuesMeanNoFilter() {
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        for (String body : List.of("{}", "{\"sort\":[],\"filters\":{}}", "{\"sort\":null,\"filters\":null}",
                "{\"page\":\"\",\"sort\":[{\"field\":\"\",\"direction\":\"\"}],"
                        + "\"filters\":{\"scope\":\"\",\"phrase\":\"\","
                        + "\"status\":[\"\"],\"categoryId\":\"\",\"vendorId\":\"\","
                        + "\"minPrice\":\"\",\"createdFrom\":\"\"}}")) {
            webTestClient.post().uri("/api/products/search")
                    .contentType(MediaType.APPLICATION_JSON).bodyValue(body)
                    .exchange()
                    .expectStatus().isOk();
        }
        webTestClient.post().uri("/api/products/search").exchange().expectStatus().isOk();
        verify(productQueryService, times(5)).search(argThat(request -> request.sort().isEmpty()
                && request.filtersOr(ProductSearchFilters.NONE).equals(ProductSearchFilters.NONE)), any());
    }

    @Test
    void searchBodyIsValidated() {
        for (String body : List.of("{\"size\":0}", "{\"filters\":{\"vendorId\":\"x\"}}",
                "{\"filters\":{\"minPrice\":9,\"maxPrice\":1}}",
                "{\"sort\":[{\"field\":\"price\"},{\"field\":\"createdAt\"}]}")) {
            webTestClient.post().uri("/api/products/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectBody().jsonPath(CODE).isEqualTo("VALIDATION_FAILED");
        }
    }

    @Test
    void storeManagerSearchingByVendorIdGetsOwnerViewer() {
        when(vendorContextService.requireApprovedVendor(argThat(user -> USER_A.equals(user.userId()))))
                .thenReturn(Mono.just(TestData.vendor(VENDOR_A, USER_A, "APPROVED")));
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.mutateWith(asVendor(USER_A))
                .post().uri("/api/products/search")
                .bodyValue(Map.of("sort", List.of(Map.of("field", "updatedAt", "direction", "DESC")),
                        "filters", Map.of("vendorId", VENDOR_A, "status", List.of("INACTIVE"))))
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(argThat(request -> VENDOR_A.equals(request.filters().vendorId())
                && request.filters().status().equals(List.of(ProductStatus.INACTIVE))),
                eq(CatalogViewer.owner(VENDOR_A)));
    }

    @Test
    void unapprovedStoreManagerStaysPublic() {
        when(vendorContextService.requireApprovedVendor(any())).thenReturn(Mono.error(new VendorNotActiveException()));
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.mutateWith(asVendor(USER_A))
                .post().uri("/api/products/search")
                .bodyValue(Map.of("filters", Map.of("vendorId", VENDOR_A)))
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(any(), eq(CatalogViewer.publicOnly()));
    }

    @Test
    void storeManagerDetailGetsOwnerViewer() {
        Product hidden = TestData.product(PRODUCT_ID, VENDOR_A, AUDIO).withStatus(ProductStatus.INACTIVE,
                TestData.NOW);
        when(vendorContextService.requireApprovedVendor(argThat(user -> USER_A.equals(user.userId()))))
                .thenReturn(Mono.just(TestData.vendor(VENDOR_A, USER_A, "APPROVED")));
        when(productQueryService.findById(PRODUCT_ID, CatalogViewer.owner(VENDOR_A))).thenReturn(Mono.just(
                ProductMapper.toFullDetail(hidden, null, List.of(), null, AvailabilityResponse.unknown())));

        webTestClient.mutateWith(asVendor(USER_A))
                .get().uri("/api/products/{id}", PRODUCT_ID)
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("INACTIVE");
    }

    @Test
    void storeManagerWithoutUserIdStaysPublic() {
        when(productQueryService.search(any(), any())).thenReturn(Mono.just(emptyPage()));

        webTestClient.post().uri("/api/products/search")
                .bodyValue(Map.of("filters", Map.of("vendorId", VENDOR_A)))
                .headers(gateway(STORE))
                .exchange()
                .expectStatus().isOk();
        verify(productQueryService).search(any(), eq(CatalogViewer.publicOnly()));
        verifyNoInteractions(vendorContextService);
    }

    @Test
    void detailWithoutPermissionUsesPublicView() {
        when(productQueryService.findById(PRODUCT_ID, CatalogViewer.publicOnly())).thenReturn(Mono.just(
                ProductMapper.toDetail(TestData.product(PRODUCT_ID, VENDOR_A, AUDIO), null, List.of(), null,
                        AvailabilityResponse.unknown())));

        webTestClient.get().uri("/api/products/{id}", PRODUCT_ID)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(PRODUCT_ID)
                .jsonPath("$.status").doesNotExist()
                .jsonPath("$.vendorActive").doesNotExist();
    }

    @Test
    void detailWithProductsReadShowsHiddenProduct() {
        Product hidden = TestData.product(PRODUCT_ID, VENDOR_A, AUDIO).withStatus(ProductStatus.INACTIVE,
                TestData.NOW);
        when(productQueryService.findById(PRODUCT_ID, CatalogViewer.everything())).thenReturn(Mono.just(
                ProductMapper.toFullDetail(hidden, null, List.of(), null, AvailabilityResponse.unknown())));

        webTestClient.mutateWith(asStaff()).get().uri("/api/products/{id}", PRODUCT_ID)
                .headers(gateway(ALL))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("INACTIVE")
                .jsonPath("$.vendorId").isEqualTo(VENDOR_A);
    }

    @Test
    void invertedPriceRangeIsRejected() {
        webTestClient.post().uri("/api/products/search")
                .bodyValue(Map.of("filters", Map.of("minPrice", 500, "maxPrice", 100)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath(CODE).isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors[0].field").isEqualTo("filters.maxPrice");
    }

    @Test
    void oversizedPageIsRejected() {
        webTestClient.post().uri("/api/products/{productId}/reviews/search", PRODUCT_ID)
                .bodyValue(Map.of("size", 101))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath(CODE).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void hiddenProductIsNotFound() {
        when(productQueryService.findById(PRODUCT_ID, CatalogViewer.publicOnly()))
                .thenReturn(Mono.error(new ProductNotFoundException(PRODUCT_ID)));

        webTestClient.get().uri("/api/products/{id}", PRODUCT_ID)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.NOT_FOUND)
                .expectBody()
                .jsonPath(CODE).isEqualTo("PRODUCT_NOT_FOUND");
    }

    private static PageResponse<ProductSummaryResponse> emptyPage() {
        return PageResponse.of(List.of(), new PageQuery(0, 20), 0);
    }
}
