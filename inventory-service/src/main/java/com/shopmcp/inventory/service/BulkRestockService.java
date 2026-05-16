package com.shopmcp.inventory.service;

import com.shopmcp.inventory.config.BulkProperties;
import com.shopmcp.inventory.dto.request.BulkRestockItem;
import com.shopmcp.inventory.dto.request.BulkRestockRequest;
import com.shopmcp.inventory.dto.request.RestockRequest;
import com.shopmcp.inventory.dto.response.BulkItemResult;
import com.shopmcp.inventory.dto.response.BulkResultResponse;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class BulkRestockService {

    private final InventoryService inventoryService;
    private final BulkProperties properties;

    public BulkRestockService(InventoryService inventoryService, BulkProperties properties) {
        this.inventoryService = inventoryService;
        this.properties = properties;
    }

    public Mono<BulkResultResponse> restock(InventoryScope scope, BulkRestockRequest request) {
        return Mono.defer(() -> {
            BulkRows.requireValid(request.items().stream().map(BulkRestockItem::productId).toList(),
                    properties.maxItems());
            return Flux.fromIterable(request.items())
                    .flatMapSequential(item -> restockOne(scope, item), properties.concurrency())
                    .collectList()
                    .map(BulkResultResponse::of);
        });
    }

    private Mono<BulkItemResult> restockOne(InventoryScope scope, BulkRestockItem item) {
        return inventoryService.restock(scope.vendorId(), item.productId(),
                        new RestockRequest(item.quantity(), item.note()), scope.userId())
                .map(stock -> BulkItemResult.ok(item.productId(), stock.availableQuantity()))
                .onErrorResume(error -> Mono.just(BulkItemResult.failed(item.productId(), BulkRows.code(error),
                        BulkRows.message(item.productId(), error))));
    }
}
