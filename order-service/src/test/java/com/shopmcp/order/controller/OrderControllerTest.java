package com.shopmcp.order.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.springframework.http.HttpStatus;
import java.nio.charset.StandardCharsets;
import com.shopmcp.order.mapper.OrderMapper;
import com.shopmcp.order.dto.request.CheckoutRequest;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.entity.Order;
import com.shopmcp.order.entity.OrderStatus;
import com.shopmcp.order.exception.IdempotencyKeyReusedException;
import com.shopmcp.order.exception.IdempotencyRequestInProgressException;
import com.shopmcp.order.exception.InvalidOrderStateException;
import com.shopmcp.order.exception.OrderNotFoundException;
import com.shopmcp.order.security.AccessScope;
import com.shopmcp.order.security.CurrentUser;
import com.shopmcp.order.service.IdempotentResult;
import com.shopmcp.order.service.OrderFilter;
import com.shopmcp.order.service.OrderQueryService;
import com.shopmcp.order.support.GatewayHeaders;
import com.shopmcp.order.support.TestData;
import com.shopmcp.order.web.PageQuery;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import reactor.core.publisher.Mono;

class OrderControllerTest extends ControllerTestBase {

    private static final String ORDERS = "/api/orders/search";
    private static final String CHECKOUT = "/api/orders/checkout";
    private static final String ALL = "ALL";
    private static final String CHECKOUT_BODY = "{\"addressId\":\"" + TestData.ADDRESS_ID + "\"}";
    private static final String PAY_BODY = "{\"method\":\"CARD\",\"cardToken\":\"tok_visa\"}";

    @Test
    void missingUserIdIsUnauthorized() {
        webTestClient.post().uri(ORDERS)
                .bodyValue(Map.of()).exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void checkoutReturnsCreatedWithLocation() {
        Order order = TestData.pendingOrder(TestData.USER_ID);
        when(checkoutService.checkout(any(CurrentUser.class), eq(TestData.IDEMPOTENCY_KEY), any(CheckoutRequest.class)))
                .thenReturn(Mono.just(IdempotentResult.created(ORDER_MAPPER.toResponse(order), order.getId())));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().location("/api/orders/" + order.getId())
                .expectHeader().doesNotExist(IdempotentResponses.REPLAYED_HEADER)
                .expectBody()
                .jsonPath("$.status").isEqualTo("PENDING_PAYMENT")
                .jsonPath("$.totalAmount").isEqualTo(2647.00)
                .jsonPath("$.items.length()").isEqualTo(2);
    }

    @Test
    void replayedCheckoutCarriesTheReplayHeader() {
        Order order = TestData.pendingOrder(TestData.USER_ID);
        when(checkoutService.checkout(any(), any(), any()))
                .thenReturn(Mono.just(IdempotentResult.replay(201, ORDER_MAPPER.toResponse(order), order.getId())));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals(IdempotentResponses.REPLAYED_HEADER, "true")
                .expectBody().jsonPath("$.id").isEqualTo(order.getId());
    }

    @Test
    void missingIdempotencyKeyIsRejected() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_KEY_MISSING");

        verifyNoInteractions(checkoutService);
    }

    @Test
    void idempotencyKeyMustBeAUuid() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, "not-a-uuid")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");

        verifyNoInteractions(checkoutService);
    }

    @Test
    void reusedKeyWithDifferentBodyIsUnprocessable() {
        when(checkoutService.checkout(any(), any(), any())).thenReturn(Mono.error(new IdempotencyKeyReusedException()));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void requestStillInProgressAsksToRetry() {
        when(checkoutService.checkout(any(), any(), any()))
                .thenReturn(Mono.error(new IdempotencyRequestInProgressException(1)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(CHECKOUT_BODY)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectHeader().valueEquals("Retry-After", "1")
                .expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_REQUEST_IN_PROGRESS");
    }

    @Test
    void checkoutValidatesTheBody() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(CHECKOUT)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"addressId\":\"home\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors[0].field").isEqualTo("addressId");
    }

    @Test
    void replayedDeclineIsAProblemDocument() {
        String orderId = TestData.pendingOrder(TestData.USER_ID).getId();
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("status", 402);
        problem.put("code", "PAYMENT_DECLINED");
        problem.put("paymentId", TestData.PAYMENT_ID);
        when(paymentService.pay(any(), eq(orderId), eq(TestData.IDEMPOTENCY_KEY), any()))
                .thenReturn(Mono.just(IdempotentResult.replay(402, problem, orderId)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri("/api/orders/{id}/pay", orderId)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(PAY_BODY)
                .exchange()
                .expectStatus().isEqualTo(402)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectHeader().valueEquals(IdempotentResponses.REPLAYED_HEADER, "true")
                .expectBody().jsonPath("$.code").isEqualTo("PAYMENT_DECLINED");
    }

    @Test
    void paymentRequiresAMethod() {
        String orderId = TestData.pendingOrder(TestData.USER_ID).getId();

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri("/api/orders/{id}/pay", orderId)
                .header(IdempotentResponses.IDEMPOTENCY_KEY, TestData.IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");

        verifyNoInteractions(paymentService);
    }

    @Test
    void paymentWithoutKeyIsRejected() {
        String orderId = TestData.pendingOrder(TestData.USER_ID).getId();

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri("/api/orders/{id}/pay", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(PAY_BODY)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_KEY_MISSING");
    }

    @Test
    void anotherUsersOrderIsNotFound() {
        Order order = TestData.pendingOrder(TestData.OTHER_USER_ID);
        when(queryService.get(argThat(user -> TestData.USER_ID.equals(user.userId())), eq(order.getId())))
                .thenReturn(Mono.error(new OrderNotFoundException(order.getId())));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get().uri("/api/orders/{id}", order.getId())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("ORDER_NOT_FOUND");
    }

    @Test
    void orderIdMustBeAUuid() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get().uri("/api/orders/ORD-1")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void listsMyOrdersWithFilters() {
        Order order = TestData.pendingOrder(TestData.USER_ID);
        PageQuery page = new PageQuery(1, 5);
        when(queryService.list(argThat(user -> TestData.USER_ID.equals(user.userId())),
                eq(OrderFilter.byStatus(OrderStatus.PENDING_PAYMENT)), eq(page), eq(OrderQueryService.DEFAULT_SORT)))
                .thenReturn(Mono.just(PageResponse.of(List.of(ORDER_MAPPER.toSummary(order)), page, 1)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("page", 1, "size", 5, "filters", Map.of("status", List.of("PENDING_PAYMENT"))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].orderNumber").isEqualTo(order.getOrderNumber())
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void unknownStatusFilterNamesTheAcceptedValues() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("filters", Map.of("status", List.of("LOST"))))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors[0].field").isEqualTo("filters.status[0]")
                .jsonPath("$.errors[0].message").value(String.class, message ->
                        assertThat(message).startsWith("must be one of PENDING_PAYMENT, "));
    }

    @Test
    void oversizedPageIsInvalid() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("size", 500))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void onlyOneSortFieldIsAccepted() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("sort", List.of(Map.of("field", "createdAt"), Map.of("field", "totalAmount"))))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors[0].message").isEqualTo("only one sort field is supported");
    }

    @Test
    void theOldListAddressIsGone() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get().uri("/api/orders")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void unknownSortFieldIsInvalid() {
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("sort", List.of(Map.of("field", "userId", "direction", "ASC"))))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void cancelWithoutBodyUsesTheDefaultReason() {
        Order order = TestData.pendingOrder(TestData.USER_ID);
        when(cancellationService.cancel(any(), eq(order.getId()), isNull()))
                .thenReturn(Mono.just(ORDER_MAPPER.toResponse(order)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post()
                .uri("/api/orders/{id}/cancel", order.getId())
                .exchange()
                .expectStatus().isOk();

        verify(cancellationService).cancel(any(), eq(order.getId()), isNull());
    }

    @Test
    void cancellingAShippedOrderConflicts() {
        String orderId = TestData.pendingOrder(TestData.USER_ID).getId();
        when(cancellationService.cancel(any(), eq(orderId), any()))
                .thenReturn(Mono.error(new InvalidOrderStateException(OrderStatus.SHIPPED, "Cannot cancel.")));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post()
                .uri("/api/orders/{id}/cancel", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"reason\":\"Changed my mind\"}")
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("INVALID_ORDER_STATE")
                .jsonPath("$.currentStatus").isEqualTo("SHIPPED");
    }

    @Test
    void forwardedReadPermissionAndEveryFilterReachTheQueryService() {
        Order order = TestData.confirmedOrder(TestData.OTHER_USER_ID);
        PageQuery page = new PageQuery(0, 20);
        OrderFilter filter = new OrderFilter(List.of(OrderStatus.CONFIRMED), TestData.OTHER_USER_ID, TestData.VENDOR_A,
                Instant.parse("2026-10-01T00:00:00Z"), Instant.parse("2026-10-31T23:59:59Z"));
        when(queryService.list(argThat(user -> user.hasScope(AccessScope.ALL)), eq(filter), eq(page),
                eq(OrderQueryService.DEFAULT_SORT)))
                .thenReturn(Mono.just(PageResponse.of(List.of(ORDER_MAPPER.toFullSummary(order)), page, 1)));

        webTestClient.mutateWith(GatewayHeaders.staff(TestData.ADMIN_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("filters", Map.of("status", List.of("CONFIRMED"), "userId", TestData.OTHER_USER_ID,
                        "vendorId", TestData.VENDOR_A, "createdFrom", "2026-10-01T00:00:00Z",
                        "createdTo", "2026-10-31T23:59:59Z")))
                .headers(GatewayHeaders.scopes(ALL))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].userId").isEqualTo(TestData.OTHER_USER_ID)
                .jsonPath("$.content[0].itemCount").isEqualTo(3);
    }

    @Test
    void rolesAloneGrantNoPermissions() {
        when(queryService.list(any(), any(), any(), any()))
                .thenReturn(Mono.just(PageResponse.of(List.of(), new PageQuery(0, 20), 0)));

        webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post().uri(ORDERS)
                .bodyValue(Map.of())
                .exchange()
                .expectStatus().isOk();

        verify(queryService).list(argThat(user -> user.scopes().isEmpty()), any(), any(), any());
    }

    @Test
    void reversedDateRangeIsInvalid() {
        webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("filters", Map.of("createdFrom", "2026-10-31T00:00:00Z", "createdTo",
                        "2026-10-01T00:00:00Z")))
                .headers(GatewayHeaders.scopes(ALL))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");

        verifyNoInteractions(queryService);
    }

    @Test
    void malformedDateIsInvalid() {
        webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post().uri(ORDERS)
                .bodyValue(Map.of("filters", Map.of("createdFrom", "yesterday")))
                .headers(GatewayHeaders.scopes(ALL))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void readerGetsTheFullView() {
        Order order = TestData.confirmedOrder(TestData.OTHER_USER_ID);
        when(queryService.get(argThat(user -> user.hasScope(AccessScope.ALL)), eq(order.getId())))
                .thenReturn(Mono.just(ORDER_MAPPER.toFullResponse(order)));

        webTestClient.mutateWith(GatewayHeaders.staff(TestData.ADMIN_ID)).get().uri("/api/orders/{id}", order.getId())
                .headers(GatewayHeaders.scopes(ALL))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(TestData.OTHER_USER_ID)
                .jsonPath("$.reservationId").isEqualTo(TestData.RESERVATION_ID)
                .jsonPath("$.statusHistory[0].changedBy").isEqualTo(TestData.OTHER_USER_ID);
    }

    @Test
    void ownViewOmitsStaffFields() {
        Order order = TestData.confirmedOrder(TestData.USER_ID);
        when(queryService.get(any(), eq(order.getId()))).thenReturn(Mono.just(ORDER_MAPPER.toResponse(order)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get().uri("/api/orders/{id}", order.getId())
                .headers(GatewayHeaders.scopes())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(order.getId())
                .jsonPath("$.userId").doesNotExist()
                .jsonPath("$.reservationId").doesNotExist()
                .jsonPath("$.statusHistory[0].changedBy").doesNotExist();
    }

    @Test
    void managerCancelForwardsTheReasonAndScope() {
        Order order = TestData.pendingOrder(TestData.OTHER_USER_ID);
        when(cancellationService.cancel(argThat(user -> user.hasScope(AccessScope.ALL)),
                eq(order.getId()), eq("Fraudulent account use")))
                .thenReturn(Mono.just(ORDER_MAPPER.toFullResponse(order)));

        webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post()
                .uri("/api/orders/{id}/cancel", order.getId())
                .headers(GatewayHeaders.scopes(ALL))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"reason\":\"Fraudulent account use\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.userId").isEqualTo(TestData.OTHER_USER_ID);
    }

    @Test
    void cancelReasonLongerThan255IsInvalid() {
        String orderId = TestData.pendingOrder(TestData.USER_ID).getId();

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).post()
                .uri("/api/orders/{id}/cancel", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"reason\":\"" + "x".repeat(256) + "\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");

        verifyNoInteractions(cancellationService);
    }

    @Test
    void managerDelivers() {
        Order order = TestData.confirmedOrder(TestData.USER_ID);
        when(fulfilmentService.deliver(argThat(user -> TestData.ADMIN_ID.equals(user.userId())), eq(order.getId())))
                .thenReturn(Mono.just(ORDER_MAPPER.toFullResponse(order)));

        webTestClient.mutateWith(GatewayHeaders.staff(TestData.ADMIN_ID)).post()
                .uri("/api/orders/{id}/deliver", order.getId())
                .headers(GatewayHeaders.scopes(ALL))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(order.getId())
                .jsonPath("$.userId").isEqualTo(TestData.USER_ID);
    }

    @Test
    void deliverWithoutUserIsUnauthorized() {
        String orderId = TestData.confirmedOrder(TestData.USER_ID).getId();

        webTestClient.post().uri("/api/orders/{id}/deliver", orderId)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");

        verifyNoInteractions(fulfilmentService);
    }

    @Test
    void invoiceIsAPdfForAPaidOrderAndAConflictForAnUnpaidOne() {
        Order paid = TestData.confirmedOrder(TestData.USER_ID);
        Order unpaid = TestData.pendingOrder(TestData.USER_ID);
        when(queryService.get(any(), eq(paid.getId()))).thenReturn(Mono.just(new OrderMapper().toResponse(paid)));
        when(queryService.get(any(), eq(unpaid.getId())))
                .thenReturn(Mono.just(new OrderMapper().toResponse(unpaid)));

        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get()
                .uri("/api/orders/{id}/invoice", paid.getId()).exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_PDF)
                .expectHeader().valueMatches("Content-Disposition", "attachment; filename=\"invoice-ORD-.*\\.pdf\"")
                .expectBody(byte[].class).value(pdf -> assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII))
                        .isEqualTo("%PDF-"));
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get()
                .uri("/api/orders/{id}/invoice", unpaid.getId()).exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody().jsonPath("$.code").isEqualTo("INVOICE_NOT_AVAILABLE");
        webTestClient.mutateWith(GatewayHeaders.customer(TestData.USER_ID)).get()
                .uri("/api/orders/nope/invoice").exchange()
                .expectStatus().isBadRequest();
    }
}
