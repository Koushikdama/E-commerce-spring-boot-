package com.shopmcp.product.service;

import com.shopmcp.product.client.dto.VendorSummaryDto;
import com.shopmcp.product.config.BulkProperties;
import com.shopmcp.product.dto.request.BulkPriceItem;
import com.shopmcp.product.dto.request.BulkPriceRequest;
import com.shopmcp.product.dto.response.BulkItemResult;
import com.shopmcp.product.dto.response.BulkResultResponse;
import com.shopmcp.product.entity.Product;
import com.shopmcp.product.exception.ProductNotFoundException;
import com.shopmcp.product.repository.ProductRepository;
import com.shopmcp.product.security.CurrentUser;
import com.shopmcp.product.util.Money;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class BulkPriceService {

    private final VendorContextService vendorContextService;
    private final ProductRepository productRepository;
    private final TimeSource timeSource;
    private final BulkProperties properties;

    public BulkPriceService(VendorContextService vendorContextService, ProductRepository productRepository,
                            TimeSource timeSource, BulkProperties properties) {
        this.vendorContextService = vendorContextService;
        this.productRepository = productRepository;
        this.timeSource = timeSource;
        this.properties = properties;
    }

    public Mono<BulkResultResponse> changePrices(CurrentUser user, BulkPriceRequest request) {
        return Mono.defer(() -> {
            BulkRows.requireValid(request.items().stream().map(BulkPriceItem::productId).toList(),
                    properties.maxItems());
            return vendorContextService.requireApprovedVendor(user)
                    .flatMap(vendor -> Flux.fromIterable(request.items())
                            .flatMapSequential(item -> changeOne(vendor, item), properties.concurrency())
                            .collectList())
                    .map(BulkResultResponse::of);
        });
    }

    private Mono<BulkItemResult> changeOne(VendorSummaryDto vendor, BulkPriceItem item) {
        BigDecimal price = Money.normalize(item.price());
        return productRepository.update(item.productId(), current -> repriced(
                        Ownership.requireOwned(current, vendor.id()), price, item.mrp()))
                .switchIfEmpty(Mono.error(() -> new ProductNotFoundException(item.productId())))
                .map(updated -> BulkItemResult.ok(updated.id(), updated.price(), updated.mrp()))
                .onErrorResume(error -> Mono.just(BulkItemResult.failed(item.productId(), BulkRows.code(error),
                        BulkRows.message(item.productId(), error))));
    }

    private Product repriced(Product product, BigDecimal price, BigDecimal requestedMrp) {
        BigDecimal mrp = requestedMrp == null ? product.mrp() : Money.normalize(requestedMrp);
        return product.withPricing(price, mrp == null || mrp.compareTo(price) < 0 ? price : mrp, timeSource.now());
    }
}
