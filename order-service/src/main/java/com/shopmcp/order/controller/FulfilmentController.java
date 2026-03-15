package com.shopmcp.order.controller;

import com.shopmcp.order.config.OpenApiConfig;
import com.shopmcp.order.dto.request.FulfilmentSearchFilters;
import com.shopmcp.order.dto.request.SearchRequest;
import com.shopmcp.order.dto.request.ShipItemRequest;
import com.shopmcp.order.dto.response.FulfilmentResponse;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.security.CurrentUserResolver;
import com.shopmcp.order.service.FulfilmentFilter;
import com.shopmcp.order.service.FulfilmentService;
import com.shopmcp.order.web.PageQuery;
import com.shopmcp.order.web.SortQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/fulfilments")
@Tag(name = "Fulfilments", description = "Order lines a shop has to ship")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class FulfilmentController {

    private static final String FULFILMENT_ID = "fulfilmentId";
    private static final String PLACED_TO = "filters.placedTo";

    private final CurrentUserResolver currentUserResolver;
    private final FulfilmentService fulfilmentService;

    public FulfilmentController(CurrentUserResolver currentUserResolver, FulfilmentService fulfilmentService) {
        this.currentUserResolver = currentUserResolver;
        this.fulfilmentService = fulfilmentService;
    }

    @PostMapping("/search")
    @Operation(summary = "Search fulfilments",
            description = "Order lines of paid orders, newest first. With orders:read, lines of every shop "
                    + "filtered by vendorId, orderId, status and placement time, including the buyer; "
                    + "otherwise only the lines of the caller's own shop.")
    public Mono<PageResponse<FulfilmentResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<FulfilmentSearchFilters> body) {
        SearchRequest<FulfilmentSearchFilters> request = SearchRequest.orEmpty(body);
        FulfilmentSearchFilters filters = request.filtersOr(FulfilmentSearchFilters.NONE);
        QueryParams.requireOrdered(filters.placedFrom(), filters.placedTo(), PLACED_TO);
        SortQuery.requireNewestFirst(request.sort(), "placedAt");
        FulfilmentFilter filter = new FulfilmentFilter(filters.vendorId(), filters.orderId(), filters.status(),
                filters.placedFrom(), filters.placedTo());
        PageQuery page = request.pageQuery();
        return currentUserResolver.currentUser()
                .flatMap(user -> fulfilmentService.list(user, filter, page));
    }

    @GetMapping("/{fulfilmentId}")
    @Operation(summary = "Get a fulfilment",
            description = "With orders:read, any line including the buyer; otherwise a line of the caller's own "
                    + "shop.")
    public Mono<FulfilmentResponse> getFulfilment(
            @PathVariable String fulfilmentId) {
        String id = QueryParams.uuid(fulfilmentId, FULFILMENT_ID);
        return currentUserResolver.currentUser()
                .flatMap(user -> fulfilmentService.get(user, id));
    }

    @PostMapping("/{fulfilmentId}/ship")
    @Operation(summary = "Ship a fulfilment",
            description = "Marks a pending line of the caller's own shop as shipped and rolls the order status up.")
    public Mono<FulfilmentResponse> ship(
            @PathVariable String fulfilmentId,
            @Valid @RequestBody ShipItemRequest request) {
        String id = QueryParams.uuid(fulfilmentId, FULFILMENT_ID);
        return currentUserResolver.currentUser()
                .flatMap(user -> fulfilmentService.ship(user, id, request));
    }
}
