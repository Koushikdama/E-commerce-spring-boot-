package com.shopmcp.inventory.controller;

import com.shopmcp.inventory.config.OpenApiConfig;
import com.shopmcp.inventory.dto.request.BulkRestockRequest;
import com.shopmcp.inventory.dto.request.AdjustStockRequest;
import com.shopmcp.inventory.dto.request.InventorySearchFilters;
import com.shopmcp.inventory.dto.request.MovementFilter;
import com.shopmcp.inventory.dto.request.RestockRequest;
import com.shopmcp.inventory.dto.request.SearchRequest;
import com.shopmcp.inventory.dto.request.UpdateThresholdRequest;
import com.shopmcp.inventory.dto.response.BulkResultResponse;
import com.shopmcp.inventory.dto.response.InventoryResponse;
import com.shopmcp.inventory.dto.response.PageResponse;
import com.shopmcp.inventory.dto.response.StockMovementResponse;
import com.shopmcp.inventory.service.BulkRestockService;
import com.shopmcp.inventory.service.InventoryAccessService;
import com.shopmcp.inventory.service.InventoryService;
import com.shopmcp.inventory.service.StockMovementService;
import com.shopmcp.inventory.validation.InventorySort;
import com.shopmcp.inventory.validation.MovementSort;
import com.shopmcp.inventory.validation.RequestIds;
import com.shopmcp.inventory.web.CsvExporter;
import com.shopmcp.inventory.web.CsvTable;
import com.shopmcp.inventory.web.PageQuery;
import com.shopmcp.inventory.web.Paging;
import com.shopmcp.inventory.web.SortQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.hibernate.validator.constraints.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/inventory")
@Tag(name = "inventory")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class InventoryController {

    private static final String PRODUCT_ID = "productId";
    private static final CsvTable<InventoryResponse> INVENTORY_CSV = CsvTable.<InventoryResponse>create()
            .column("productId", InventoryResponse::productId)
            .column("vendorId", InventoryResponse::vendorId)
            .column("availableQuantity", InventoryResponse::availableQuantity)
            .column("reservedQuantity", InventoryResponse::reservedQuantity)
            .column("lowStockThreshold", InventoryResponse::lowStockThreshold)
            .column("lowStock", InventoryResponse::lowStock)
            .column("updatedAt", InventoryResponse::updatedAt);
    private static final String READ_RULE = "Gateway rule inventory-read: inventory:read sees every store, "
            + "store:manage sees only the caller's own store.";
    private static final String WRITE_RULE = "Gateway rule inventory-write: store:manage, own store only. "
            + "A product of another store is reported as not found.";

    private final InventoryAccessService accessService;
    private final InventoryService inventoryService;
    private final StockMovementService stockMovementService;
    private final BulkRestockService bulkRestockService;
    private final CsvExporter csvExporter;
    private final Paging paging;

    public InventoryController(InventoryAccessService accessService, InventoryService inventoryService,
                               StockMovementService stockMovementService,
                               BulkRestockService bulkRestockService, CsvExporter csvExporter,
                               Paging paging) {
        this.accessService = accessService;
        this.inventoryService = inventoryService;
        this.stockMovementService = stockMovementService;
        this.bulkRestockService = bulkRestockService;
        this.csvExporter = csvExporter;
        this.paging = paging;
    }

    @PostMapping("/search")
    @Operation(summary = "Search inventory",
            description = READ_RULE + " The vendorId filter applies only to inventory:read callers. Sorts by "
                    + "updatedAt, createdAt or availableQuantity.")
    public Mono<PageResponse<InventoryResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<InventorySearchFilters> body) {
        SearchRequest<InventorySearchFilters> request = SearchRequest.orEmpty(body);
        return Mono.defer(() -> find(request, paging.of(request.page(), request.size())));
    }

    @PostMapping(value = "/export", produces = CsvExporter.TEXT_CSV_VALUE)
    @Operation(summary = "Export inventory as CSV",
            description = READ_RULE + " The rows POST /api/inventory/search would return."
                    + CsvExporter.DESCRIPTION)
    public Mono<ResponseEntity<String>> export(
            @Valid @RequestBody(required = false) SearchRequest<InventorySearchFilters> body) {
        SearchRequest<InventorySearchFilters> request = SearchRequest.orEmpty(body);
        return Mono.defer(() -> csvExporter.export("inventory", INVENTORY_CSV, page -> find(request, page)));
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Get the stock of one product", description = READ_RULE)
    public Mono<InventoryResponse> get(@PathVariable @UUID String productId) {
        return accessService.readScope().flatMap(scope -> inventoryService.get(scope, productId));
    }

    @PostMapping("/{productId}/movements/search")
    @Operation(summary = "Stock movement history of one product", description = READ_RULE)
    public Mono<PageResponse<StockMovementResponse>> searchMovements(
            @PathVariable @UUID String productId,
            @Valid @RequestBody(required = false) SearchRequest<MovementFilter> body) {
        return Mono.defer(() -> {
            SearchRequest<MovementFilter> request = SearchRequest.orEmpty(body);
            MovementSort.requireFixed(request.sort());
            MovementFilter filter = request.filtersOr(MovementFilter.NONE);
            PageQuery pageQuery = paging.of(request.page(), request.size());
            return accessService.readScope()
                    .flatMap(scope -> stockMovementService.find(scope, productId, filter, pageQuery));
        });
    }

    @PostMapping("/bulk/restock")
    @Operation(summary = "Add units to many products of the caller's store",
            description = WRITE_RULE + " Every row is handled on its own: the answer is 200 with one result "
                    + "per row, and a failed row does not undo the others. A product may appear only once.")
    public Mono<BulkResultResponse> restockMany(@Valid @RequestBody BulkRestockRequest request) {
        return accessService.writeScope().flatMap(scope -> bulkRestockService.restock(scope, request));
    }

    @PostMapping("/{productId}/restock")
    @Operation(summary = "Add units to a product of the caller's store", description = WRITE_RULE)
    public Mono<InventoryResponse> restock(@PathVariable String productId,
                                           @Valid @RequestBody RestockRequest request) {
        return Mono.defer(() -> {
            RequestIds.requireUuid(PRODUCT_ID, productId);
            return accessService.writeScope().flatMap(scope ->
                    inventoryService.restock(scope.vendorId(), productId, request, scope.userId()));
        });
    }

    @PutMapping("/{productId}/adjust")
    @Operation(summary = "Set the available quantity of a product of the caller's store", description = WRITE_RULE)
    public Mono<InventoryResponse> adjust(@PathVariable String productId,
                                          @Valid @RequestBody AdjustStockRequest request) {
        return Mono.defer(() -> {
            RequestIds.requireUuid(PRODUCT_ID, productId);
            return accessService.writeScope().flatMap(scope ->
                    inventoryService.adjust(scope.vendorId(), productId, request, scope.userId()));
        });
    }

    @PatchMapping("/{productId}/threshold")
    @Operation(summary = "Change the low-stock threshold of a product of the caller's store",
            description = WRITE_RULE)
    public Mono<InventoryResponse> updateThreshold(@PathVariable String productId,
                                                   @Valid @RequestBody UpdateThresholdRequest request) {
        return Mono.defer(() -> {
            RequestIds.requireUuid(PRODUCT_ID, productId);
            return accessService.writeScope().flatMap(scope ->
                    inventoryService.updateThreshold(scope.vendorId(), productId, request));
        });
    }

    private Mono<PageResponse<InventoryResponse>> find(SearchRequest<InventorySearchFilters> request, PageQuery page) {
        InventorySearchFilters filters = request.filtersOr(InventorySearchFilters.NONE);
        SortQuery sort = InventorySort.of(request.sort());
        return accessService.readScope()
                .flatMap(scope -> inventoryService.list(scope, filters.vendorId(),
                        Boolean.TRUE.equals(filters.lowStockOnly()), sort, page));
    }
}
