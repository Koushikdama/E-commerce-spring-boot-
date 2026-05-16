package com.shopmcp.product.controller;

import com.shopmcp.product.config.OpenApiConfig;
import com.shopmcp.product.dto.request.BulkPriceRequest;
import com.shopmcp.product.dto.request.CreateProductRequest;
import com.shopmcp.product.dto.request.UpdateProductRequest;
import com.shopmcp.product.dto.request.UpdateProductStatusRequest;
import com.shopmcp.product.dto.response.BulkResultResponse;
import com.shopmcp.product.dto.response.ManagedProductResponse;
import com.shopmcp.product.security.CurrentUserResolver;
import com.shopmcp.product.service.BulkPriceService;
import com.shopmcp.product.service.ProductManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/products")
@Tag(name = "product-management")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class ProductManagementController {

    private static final String PRODUCT_LOCATION = "/api/products/";
    private static final String PRODUCT_ID = "productId";

    private final ProductManagementService productManagementService;
    private final CurrentUserResolver currentUserResolver;
    private final BulkPriceService bulkPriceService;

    public ProductManagementController(ProductManagementService productManagementService,
                                       CurrentUserResolver currentUserResolver,
                                       BulkPriceService bulkPriceService) {
        this.productManagementService = productManagementService;
        this.currentUserResolver = currentUserResolver;
        this.bulkPriceService = bulkPriceService;
    }

    @PostMapping
    @Operation(summary = "Create product",
            description = "Creates a product and its inventory record in the caller's own store.")
    public Mono<ResponseEntity<ManagedProductResponse>> create(@Valid @RequestBody CreateProductRequest request) {
        return currentUserResolver.currentUser()
                .flatMap(user -> productManagementService.create(user, request))
                .map(product -> ResponseEntity.created(URI.create(PRODUCT_LOCATION + product.id())).body(product));
    }

    @PostMapping("/bulk/price")
    @Operation(summary = "Change the price of many products",
            description = "Sets price and, when given, mrp for products of the caller's own store. Every row is "
                    + "handled on its own: the answer is 200 with one result per row, and a failed row does not "
                    + "undo the others. Without mrp the current mrp is kept, raised to the new price if lower.")
    public Mono<BulkResultResponse> changePrices(@Valid @RequestBody BulkPriceRequest request) {
        return currentUserResolver.currentUser().flatMap(user -> bulkPriceService.changePrices(user, request));
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Update product",
            description = "Replaces editable fields and all attributes of a product in the caller's own store.")
    public Mono<ManagedProductResponse> update(@PathVariable String productId,
                                               @Valid @RequestBody UpdateProductRequest request) {
        return PathIds.uuid(PRODUCT_ID, productId)
                .flatMap(id -> currentUserResolver.currentUser()
                        .flatMap(user -> productManagementService.update(user, id, request)));
    }

    @PatchMapping("/{productId}/status")
    @Operation(summary = "Change product status",
            description = "With products:moderate: activates or deactivates any product. Otherwise, with "
                    + "store:manage: a product in the caller's own store, except activating one an admin deactivated.")
    public Mono<ManagedProductResponse> changeStatus(@PathVariable String productId,
                                                     @Valid @RequestBody UpdateProductStatusRequest request) {
        return PathIds.uuid(PRODUCT_ID, productId)
                .flatMap(id -> currentUserResolver.currentUser()
                        .flatMap(user -> productManagementService.changeStatus(user, id, request)));
    }
}
