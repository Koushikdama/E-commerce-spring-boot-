package com.shopmcp.inventory.controller;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import java.util.stream.IntStream;
import static com.shopmcp.inventory.support.Fixtures.PRODUCT_B;
import static com.shopmcp.inventory.support.Fixtures.OTHER_VENDOR_ID;
import static com.shopmcp.inventory.support.Fixtures.PRODUCT_A;
import static com.shopmcp.inventory.support.Fixtures.USER_ID;
import static com.shopmcp.inventory.support.Fixtures.VENDOR_ID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shopmcp.inventory.dto.request.MovementFilter;
import com.shopmcp.inventory.dto.request.RestockRequest;
import com.shopmcp.inventory.dto.response.InventoryResponse;
import com.shopmcp.inventory.dto.response.PageResponse;
import com.shopmcp.inventory.entity.StockMovementType;
import com.shopmcp.inventory.exception.InventoryNotFoundException;
import com.shopmcp.inventory.exception.VendorNotActiveException;
import com.shopmcp.inventory.security.InternalHeaders;
import com.shopmcp.inventory.service.InventoryScope;
import com.shopmcp.inventory.support.Fixtures;
import com.shopmcp.inventory.support.GatewayUser;
import com.shopmcp.inventory.validation.InventorySort;
import com.shopmcp.inventory.web.PageQuery;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

class InventoryControllerTest extends ControllerTestBase {

    private static final String ALL = "ALL";
    private static final String STORE = "STORE";
    private static final String UNKNOWN = "OTHER";
    private static final InventoryResponse RESPONSE = new InventoryResponse(PRODUCT_A, VENDOR_ID, 28, 0, 5, false,
            Fixtures.NOW);
    private static final InventoryScope ALL_STORES = InventoryScope.allStores(USER_ID);
    private static final InventoryScope OWN_STORE = InventoryScope.ownStore(USER_ID, VENDOR_ID);

    @Test
    void missingGatewayUserIsUnauthorized() {
        webTestClient.post().uri("/api/inventory/search")
                .bodyValue(Map.of()).exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
        webTestClient.post().uri("/api/inventory/search")
                .bodyValue(Map.of())
                .header(InternalHeaders.USER_ID, " ")
                .header(InternalHeaders.ACCESS_SCOPE, ALL)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");

        verifyNoInteractions(inventoryService, storeContextService);
    }

    @Test
    void scopeHeaderDecidesBetweenForbiddenAndOk() {
        when(inventoryService.get(ALL_STORES, PRODUCT_A)).thenReturn(Mono.just(RESPONSE));

        through("").get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
        through(UNKNOWN).get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isForbidden();
        through(ALL).get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.productId").isEqualTo(PRODUCT_A);

        verify(storeContextService, never()).requireStoreId(anyString());
    }

    @Test
    void staffListsEveryStoreWithTheOverviewFilters() {
        when(inventoryService.list(ALL_STORES, VENDOR_ID, true, InventorySort.DEFAULT, new PageQuery(1, 10)))
                .thenReturn(Mono.just(PageResponse.of(List.of(RESPONSE), new PageQuery(1, 10), 1)));

        asStaff().post().uri("/api/inventory/search")
                .bodyValue(Map.of("page", 1, "size", 10,
                        "filters", Map.of("lowStockOnly", true, "vendorId", VENDOR_ID)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.page").isEqualTo(1)
                .jsonPath("$.content[0].vendorId").isEqualTo(VENDOR_ID);

        verify(storeContextService, never()).requireStoreId(anyString());
    }

    @Test
    void ownerListIsScopedToTheirStoreAndValidatesSortAndSize() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        when(inventoryService.list(OWN_STORE, null, true, InventorySort.DEFAULT, new PageQuery(0, 20)))
                .thenReturn(Mono.just(PageResponse.of(List.of(RESPONSE), new PageQuery(0, 20), 1)));

        asOwner().post().uri("/api/inventory/search")
                .bodyValue(Map.of("filters", Map.of("lowStockOnly", true)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].productId").isEqualTo(PRODUCT_A)
                .jsonPath("$.content[0].updatedAt").isEqualTo("2026-10-14T10:15:30.123Z")
                .jsonPath("$.totalElements").isEqualTo(1);

        asOwner().post().uri("/api/inventory/search")
                .bodyValue(Map.of("sort", List.of(Map.of("field", "price", "direction", "DESC"))))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
        asOwner().post().uri("/api/inventory/search")
                .bodyValue(Map.of("size", 101))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void callerHoldingBothScopesReadsEveryStore() {
        when(inventoryService.get(ALL_STORES, PRODUCT_A)).thenReturn(Mono.just(RESPONSE));

        through(ALL + "," + STORE).get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.productId").isEqualTo(PRODUCT_A);

        verify(storeContextService, never()).requireStoreId(anyString());
    }

    @Test
    void vendorIdFilterMustBeAUuid() {
        asStaff().post().uri("/api/inventory/search")
                .bodyValue(Map.of("filters", Map.of("vendorId", "acme")))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void ownerWhoseStoreIsNotApprovedIsForbidden() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.error(new VendorNotActiveException()));

        asOwner().get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.code").isEqualTo("VENDOR_NOT_ACTIVE");
    }

    @Test
    void ownerGetOfAnotherStoresProductIsNotFound() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(OTHER_VENDOR_ID));
        when(inventoryService.get(InventoryScope.ownStore(USER_ID, OTHER_VENDOR_ID), PRODUCT_A))
                .thenReturn(Mono.error(new InventoryNotFoundException(PRODUCT_A)));

        asOwner().get().uri("/api/inventory/{id}", PRODUCT_A)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("INVENTORY_NOT_FOUND")
                .jsonPath("$.type").isEqualTo("https://shopmcp.dev/errors/inventory-not-found");
    }

    @Test
    void productIdMustBeAUuid() {
        asOwner().get().uri("/api/inventory/not-a-uuid")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void restockValidatesTheBodyAndPassesTheCaller() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        when(inventoryService.restock(eq(VENDOR_ID), eq(PRODUCT_A), any(RestockRequest.class), eq(USER_ID)))
                .thenReturn(Mono.just(RESPONSE));

        asOwner().post()
                .uri("/api/inventory/{id}/restock", PRODUCT_A)
                .bodyValue(Map.of("quantity", 0))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors[0].field").isEqualTo("quantity");

        asOwner().post()
                .uri("/api/inventory/not-a-uuid/restock")
                .bodyValue(Map.of("quantity", 25))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errors[0].field").isEqualTo("productId");

        asOwner().post()
                .uri("/api/inventory/{id}/restock", PRODUCT_A)
                .bodyValue(Map.of("quantity", 25, "note", "Diwali stock"))
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.availableQuantity").isEqualTo(28);
    }

    @Test
    void writeToAnotherStoresProductIsNotFound() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(OTHER_VENDOR_ID));
        when(inventoryService.restock(eq(OTHER_VENDOR_ID), eq(PRODUCT_A), any(RestockRequest.class), eq(USER_ID)))
                .thenReturn(Mono.error(new InventoryNotFoundException(PRODUCT_A)));

        asOwner().post()
                .uri("/api/inventory/{id}/restock", PRODUCT_A)
                .bodyValue(Map.of("quantity", 5))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("INVENTORY_NOT_FOUND");
    }

    @Test
    void writesAlwaysUseTheCallersOwnStore() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        when(inventoryService.updateThreshold(eq(VENDOR_ID), eq(PRODUCT_A), any())).thenReturn(Mono.just(RESPONSE));

        through(ALL + "," + STORE).patch()
                .uri("/api/inventory/{id}/threshold", PRODUCT_A)
                .bodyValue(Map.of("lowStockThreshold", 7))
                .exchange()
                .expectStatus().isOk();

        verify(storeContextService).requireStoreId(USER_ID);
    }

    @Test
    void adjustRequiresAReason() {
        asOwner().put()
                .uri("/api/inventory/{id}/adjust", PRODUCT_A)
                .bodyValue(Map.of("availableQuantity", 3))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errors[0].field").isEqualTo("reason");

        verify(inventoryService, never()).adjust(anyString(), anyString(), any(), anyString());
    }

    @Test
    void thresholdMustBeInRange() {
        asOwner().patch()
                .uri("/api/inventory/{id}/threshold", PRODUCT_A)
                .bodyValue(Map.of("lowStockThreshold", 10_001))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void ownerMovementsValidateTypeRangeAndSort() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        MovementFilter filter = new MovementFilter(List.of(StockMovementType.RESERVE),
                Instant.parse("2026-10-01T00:00:00Z"), Instant.parse("2026-10-15T00:00:00Z"));
        when(stockMovementService.find(OWN_STORE, PRODUCT_A, filter, new PageQuery(0, 20)))
                .thenReturn(Mono.just(PageResponse.of(List.of(), new PageQuery(0, 20), 0)));

        asOwner().post().uri("/api/inventory/{id}/movements/search", PRODUCT_A)
                .bodyValue(Map.of("sort", List.of(Map.of("field", "createdAt", "direction", "DESC")),
                        "filters", Map.of("type", List.of("RESERVE"), "createdFrom", "2026-10-01T00:00:00Z",
                                "createdTo", "2026-10-15T00:00:00Z")))
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.totalElements").isEqualTo(0);

        for (Map<String, Object> body : List.<Map<String, Object>>of(
                Map.of("filters", Map.of("type", List.of("SOLD"))),
                Map.of("filters", Map.of("createdFrom", "2026-10-15T00:00:00Z", "createdTo", "2026-10-01T00:00:00Z")),
                Map.of("filters", Map.of("createdFrom", "yesterday")),
                Map.of("sort", List.of(Map.of("field", "createdAt", "direction", "ASC"))),
                Map.of("sort", List.of(Map.of("field", "type", "direction", "DESC"))))) {
            asOwner().post().uri("/api/inventory/{id}/movements/search", PRODUCT_A)
                    .bodyValue(body)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.BAD_REQUEST)
                    .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
        }
        verify(stockMovementService).find(OWN_STORE, PRODUCT_A, filter, new PageQuery(0, 20));
    }

    @Test
    void staffMovementsOfUnknownProductAreNotFound() {
        when(stockMovementService.find(eq(ALL_STORES), eq(PRODUCT_A), any(), any()))
                .thenReturn(Mono.error(new InventoryNotFoundException(PRODUCT_A)));

        asStaff().post()
                .uri("/api/inventory/{id}/movements/search", PRODUCT_A)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("INVENTORY_NOT_FOUND");
    }

    private WebTestClient asStaff() {
        return webTestClient.mutate().defaultHeaders(GatewayUser.staff(USER_ID, ALL)).build();
    }

    private WebTestClient asOwner() {
        return through(STORE);
    }

    private WebTestClient through(String scopes) {
        return webTestClient.mutate().defaultHeaders(GatewayUser.vendor(USER_ID, scopes)).build();
    }

    @Test
    void bulkRestockReportsEveryRowAndKeepsGoingAfterAFailure() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        when(inventoryService.restock(eq(VENDOR_ID), eq(PRODUCT_A), any(RestockRequest.class), eq(USER_ID)))
                .thenReturn(Mono.just(RESPONSE));
        when(inventoryService.restock(eq(VENDOR_ID), eq(PRODUCT_B), any(RestockRequest.class), eq(USER_ID)))
                .thenReturn(Mono.error(new InventoryNotFoundException(PRODUCT_B)));

        asOwner().post().uri("/api/inventory/bulk/restock")
                .bodyValue(Map.of("items", List.of(Map.of("productId", PRODUCT_A, "quantity", 3),
                        Map.of("productId", PRODUCT_B, "quantity", 4))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.total").isEqualTo(2)
                .jsonPath("$.succeeded").isEqualTo(1)
                .jsonPath("$.failed").isEqualTo(1)
                .jsonPath("$.results[0].status").isEqualTo("OK")
                .jsonPath("$.results[0].availableQuantity").isEqualTo(28)
                .jsonPath("$.results[1].status").isEqualTo("FAILED")
                .jsonPath("$.results[1].code").isEqualTo("INVENTORY_NOT_FOUND");
    }

    @Test
    void bulkRestockRejectsBadRowsDuplicatesTooManyRowsAndOtherRoles() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        List<Map<String, Object>> tooMany = IntStream.range(0, 101)
                .mapToObj(row -> Map.<String, Object>of("productId", UUID.randomUUID().toString(), "quantity", 1))
                .toList();
        List<Object> bodies = List.of(Map.of("items", List.of()),
                Map.of("items", List.of(Map.of("productId", PRODUCT_A, "quantity", 0))),
                Map.of("items", List.of(Map.of("productId", "nope", "quantity", 1))),
                Map.of("items", List.of(Map.of("productId", PRODUCT_A, "quantity", 1),
                        Map.of("productId", PRODUCT_A, "quantity", 2))),
                Map.of("items", tooMany));

        bodies.forEach(body -> asOwner().post().uri("/api/inventory/bulk/restock")
                .bodyValue(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED"));
        through(ALL).post().uri("/api/inventory/bulk/restock")
                .bodyValue(Map.of("items", List.of(Map.of("productId", PRODUCT_A, "quantity", 1))))
                .exchange()
                .expectStatus().isForbidden();
        verifyNoInteractions(inventoryService);
    }

    @Test
    void exportReturnsTheSearchRowsAsCsvForTheCallersScope() {
        when(storeContextService.requireStoreId(USER_ID)).thenReturn(Mono.just(VENDOR_ID));
        when(inventoryService.list(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(Mono.just(PageResponse.of(List.of(RESPONSE), 0, 100, 1)));

        asOwner().post().uri("/api/inventory/export")
                .bodyValue(Map.of("filters", Map.of("lowStockOnly", true)))
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith("text/csv")
                .expectHeader().valueEquals("X-Export-Truncated", "false")
                .expectBody(String.class).value(csv -> assertThat(csv)
                        .startsWith("productId,vendorId,availableQuantity,")
                        .contains(PRODUCT_A + "," + VENDOR_ID + ",28,"));
        verify(inventoryService).list(eq(InventoryScope.ownStore(USER_ID, VENDOR_ID)), any(), eq(true), any(), any());
        through(UNKNOWN).post().uri("/api/inventory/export").exchange().expectStatus().isForbidden();
    }
}
