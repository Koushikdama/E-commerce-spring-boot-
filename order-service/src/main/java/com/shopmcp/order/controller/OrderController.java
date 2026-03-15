package com.shopmcp.order.controller;

import com.shopmcp.order.config.OpenApiConfig;
import com.shopmcp.order.dto.request.CancelOrderRequest;
import com.shopmcp.order.dto.request.CheckoutRequest;
import com.shopmcp.order.dto.request.OrderSearchFilters;
import com.shopmcp.order.dto.request.PayOrderRequest;
import com.shopmcp.order.dto.request.SearchRequest;
import com.shopmcp.order.dto.response.OrderResponse;
import com.shopmcp.order.dto.response.OrderSummaryResponse;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.security.CurrentUserResolver;
import com.shopmcp.order.service.CheckoutService;
import com.shopmcp.order.service.FulfilmentService;
import com.shopmcp.order.service.OrderCancellationService;
import com.shopmcp.order.service.OrderFilter;
import com.shopmcp.order.service.OrderQueryService;
import com.shopmcp.order.service.PaymentOrchestrationService;
import com.shopmcp.order.web.PageQuery;
import com.shopmcp.order.web.SortQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders", description = "Checkout, payment, order history and order management")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class OrderController {

    private static final String ORDER_ID = "orderId";
    private static final String CREATED_TO = "filters.createdTo";

    private final CurrentUserResolver currentUserResolver;
    private final CheckoutService checkoutService;
    private final PaymentOrchestrationService paymentService;
    private final OrderQueryService queryService;
    private final OrderCancellationService cancellationService;
    private final FulfilmentService fulfilmentService;

    public OrderController(CurrentUserResolver currentUserResolver, CheckoutService checkoutService,
                           PaymentOrchestrationService paymentService, OrderQueryService queryService,
                           OrderCancellationService cancellationService, FulfilmentService fulfilmentService) {
        this.currentUserResolver = currentUserResolver;
        this.checkoutService = checkoutService;
        this.paymentService = paymentService;
        this.queryService = queryService;
        this.cancellationService = cancellationService;
        this.fulfilmentService = fulfilmentService;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Check out the cart",
            description = "Creates an order from the caller's cart and reserves stock. Requires Idempotency-Key.")
    public Mono<ResponseEntity<Object>> checkout(
            @RequestHeader(IdempotentResponses.IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {
        String key = QueryParams.uuid(idempotencyKey, IdempotentResponses.IDEMPOTENCY_KEY);
        return currentUserResolver.currentUser()
                .flatMap(user -> checkoutService.checkout(user, key, request))
                .map(IdempotentResponses::toResponseEntity);
    }

    @PostMapping("/{orderId}/pay")
    @Operation(summary = "Pay for an order",
            description = "Charges the order total and confirms the order. Requires Idempotency-Key.")
    public Mono<ResponseEntity<Object>> pay(
            @PathVariable String orderId,
            @RequestHeader(IdempotentResponses.IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody PayOrderRequest request) {
        String id = QueryParams.uuid(orderId, ORDER_ID);
        String key = QueryParams.uuid(idempotencyKey, IdempotentResponses.IDEMPOTENCY_KEY);
        return currentUserResolver.currentUser()
                .flatMap(user -> paymentService.pay(user, id, key, request))
                .map(IdempotentResponses::toResponseEntity);
    }

    @PostMapping("/search")
    @Operation(summary = "Search orders",
            description = "With orders:read, searches all orders by status, user, vendor and creation time; "
                    + "otherwise the caller's own orders by status. Sorts by createdAt or totalAmount.")
    public Mono<PageResponse<OrderSummaryResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<OrderSearchFilters> body) {
        SearchRequest<OrderSearchFilters> request = SearchRequest.orEmpty(body);
        OrderSearchFilters filters = request.filtersOr(OrderSearchFilters.NONE);
        QueryParams.requireOrdered(filters.createdFrom(), filters.createdTo(), CREATED_TO);
        OrderFilter filter = new OrderFilter(filters.status(), filters.userId(), filters.vendorId(),
                filters.createdFrom(), filters.createdTo());
        PageQuery page = request.pageQuery();
        SortQuery sort = SortQuery.of(request.sort(), OrderQueryService.SORT_FIELDS, OrderQueryService.DEFAULT_SORT);
        return currentUserResolver.currentUser()
                .flatMap(user -> queryService.list(user, filter, page, sort));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get an order",
            description = "With orders:read, any order including user, reservation and history actors; "
                    + "otherwise one of the caller's own orders.")
    public Mono<OrderResponse> getOrder(
            @PathVariable String orderId) {
        String id = QueryParams.uuid(orderId, ORDER_ID);
        return currentUserResolver.currentUser()
                .flatMap(user -> queryService.get(user, id));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an order",
            description = "Cancels an unpaid order, or refunds a confirmed order that has not shipped. "
                    + "With orders:manage, any order can be cancelled and a reason is required; "
                    + "otherwise only the caller's own orders.")
    public Mono<OrderResponse> cancel(
            @PathVariable String orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request) {
        String id = QueryParams.uuid(orderId, ORDER_ID);
        String reason = request == null ? null : request.reason();
        return currentUserResolver.currentUser()
                .flatMap(user -> cancellationService.cancel(user, id, reason));
    }

    @PostMapping("/{orderId}/deliver")
    @Operation(summary = "Mark delivered", description = "Moves a SHIPPED order to DELIVERED.")
    public Mono<OrderResponse> deliver(
            @PathVariable String orderId) {
        String id = QueryParams.uuid(orderId, ORDER_ID);
        return currentUserResolver.currentUser()
                .flatMap(user -> fulfilmentService.deliver(user, id));
    }
}
