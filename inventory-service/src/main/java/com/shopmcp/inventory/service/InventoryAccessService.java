package com.shopmcp.inventory.service;

import com.shopmcp.inventory.exception.ErrorCode;
import com.shopmcp.inventory.exception.ShopException;
import com.shopmcp.inventory.security.AccessScope;
import com.shopmcp.inventory.security.CurrentUser;
import com.shopmcp.inventory.security.CurrentUserResolver;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class InventoryAccessService {

    private final CurrentUserResolver currentUserResolver;
    private final StoreContextService storeContextService;

    public InventoryAccessService(CurrentUserResolver currentUserResolver, StoreContextService storeContextService) {
        this.currentUserResolver = currentUserResolver;
        this.storeContextService = storeContextService;
    }

    public Mono<InventoryScope> readScope() {
        return currentUserResolver.currentUser()
                .flatMap(user -> user.hasScope(AccessScope.ALL)
                        ? Mono.just(InventoryScope.allStores(user.userId()))
                        : ownStore(user));
    }

    public Mono<InventoryScope> writeScope() {
        return currentUserResolver.currentUser().flatMap(this::ownStore);
    }

    private Mono<InventoryScope> ownStore(CurrentUser user) {
        if (!user.hasScope(AccessScope.STORE)) {
            return Mono.error(new ShopException(ErrorCode.FORBIDDEN,
                    "You do not have access to this inventory."));
        }
        return storeContextService.requireStoreId(user.userId())
                .map(vendorId -> InventoryScope.ownStore(user.userId(), vendorId));
    }
}
