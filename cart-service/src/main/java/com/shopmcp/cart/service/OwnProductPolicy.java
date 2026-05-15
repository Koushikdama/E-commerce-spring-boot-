package com.shopmcp.cart.service;

import com.shopmcp.cart.client.VendorClient;
import com.shopmcp.cart.client.dto.ProductSnapshotDto;
import com.shopmcp.cart.exception.OwnProductException;
import com.shopmcp.cart.security.AccessScope;
import com.shopmcp.cart.security.CurrentUserResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class OwnProductPolicy {

    private static final Logger log = LoggerFactory.getLogger(OwnProductPolicy.class);

    private final VendorClient vendorClient;
    private final CurrentUserResolver currentUserResolver;

    public OwnProductPolicy(VendorClient vendorClient, CurrentUserResolver currentUserResolver) {
        this.vendorClient = vendorClient;
        this.currentUserResolver = currentUserResolver;
    }

    public Mono<Void> requireOtherStore(String userId, ProductSnapshotDto product) {
        return currentUserResolver.hasScope(AccessScope.STORE)
                .filter(Boolean::booleanValue)
                .flatMap(storeOwner -> vendorClient.findByUserId(userId))
                .onErrorResume(DownstreamFailures::isDownstreamFailure, error -> {
                    log.atWarn().setMessage("Own product check left to checkout, vendor-service unavailable")
                            .addKeyValue("productId", product.id())
                            .addKeyValue("error", error.getMessage())
                            .log();
                    return Mono.empty();
                })
                .filter(store -> store.id().equals(product.vendorId()))
                .flatMap(store -> Mono.error(new OwnProductException(product.name())));
    }
}
