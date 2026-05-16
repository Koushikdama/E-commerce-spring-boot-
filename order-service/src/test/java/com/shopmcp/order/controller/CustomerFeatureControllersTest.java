package com.shopmcp.order.controller;

import com.shopmcp.order.entity.OrderStatus;
import com.shopmcp.order.dto.response.OrderSummaryResponse;
import com.shopmcp.order.dto.response.PayoutResponse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shopmcp.order.dto.request.AcceptReturnRequest;
import com.shopmcp.order.dto.response.CouponResponse;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.entity.CouponType;
import com.shopmcp.order.service.ReturnScope;
import com.shopmcp.order.support.GatewayHeaders;
import com.shopmcp.order.support.TestData;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

class CustomerFeatureControllersTest extends ControllerTestBase {

    private static final String CODE = "$.code";
    private static final String COUPON = "{\"code\":\"SAVE10\",\"type\":\"PERCENT\",\"value\":10,"
            + "\"expiresAt\":\"2027-01-01T00:00:00Z\"}";

    @Test
    void invalidBodiesAreRejected() {
        Map<String, String> bodies = Map.of(
                "/api/coupons", COUPON.replace("10,", "0,"),
                "/api/coupons/preview", "{\"code\":\"a b\"}",
                "/api/returns", "{\"orderId\":\"x\",\"quantity\":0}",
                "/api/returns/" + TestData.PRODUCT_A + "/reject", "{\"note\":\"no\"}",
                "/api/support/queries", "{\"type\":\"QUERY\",\"subject\":\" \",\"message\":\"m\"}",
                "/api/support/queries/" + TestData.PRODUCT_A + "/messages", "{}",
                "/api/payouts", "{\"vendorId\":\"" + TestData.VENDOR_A + "\"}");

        assertThat(bodies).allSatisfy((path, body) -> post(path, body).expectStatus().isBadRequest()
                .expectBody().jsonPath(CODE).isEqualTo("VALIDATION_FAILED"));
    }

    @Test
    void couponIsCreatedWithDefaults() {
        when(couponService.create(any(), any())).thenReturn(Mono.just(new CouponResponse("SAVE10", null,
                CouponType.PERCENT, BigDecimal.TEN, null, null, null, TestData.NOW, null, 1, true, 0, null, null,
                null)));

        post("/api/coupons", COUPON).expectStatus().isCreated().expectBody().jsonPath(CODE).isEqualTo("SAVE10");
        verify(couponService).create(any(), argThat(request -> request.active() && request.perUserLimit() == null));
    }

    @Test
    void returnsDefaultToTheCallersOwnAndVendorFilterNeedsScopeAll() {
        when(returnService.list(any(), any(), any(), any(), any()))
                .thenReturn(Mono.just(PageResponse.of(List.of(), 0, 20, 0)));

        post("/api/returns/search", "{}").expectStatus().isOk();
        verify(returnService).list(any(), eq(ReturnScope.MINE), isNull(), eq(List.of()), any());
        post("/api/returns/search", "{\"filters\":{\"vendorId\":\"" + TestData.VENDOR_A + "\"}}")
                .expectStatus().isBadRequest();
        post("/api/returns/search", "{\"filters\":{\"scope\":\"ALL\",\"vendorId\":\"" + TestData.VENDOR_A + "\"}}")
                .expectStatus().isOk();
        post("/api/returns/search", "{\"filters\":{\"scope\":\"NOPE\"}}").expectStatus().isBadRequest();
        post("/api/returns/search", "{\"sort\":[{\"field\":\"requestedAt\",\"direction\":\"ASC\"}]}")
                .expectStatus().isBadRequest();
    }

    @Test
    void acceptWorksWithoutABodyAndRestocks() {
        when(returnService.accept(any(), any(), any())).thenReturn(Mono.empty());

        webTestClient.mutateWith(GatewayHeaders.vendor(TestData.VENDOR_A_USER)).post()
                .uri("/api/returns/" + TestData.PRODUCT_A + "/accept").exchange().expectStatus().isOk();
        verify(returnService).accept(any(), eq(TestData.PRODUCT_A), argThat(AcceptReturnRequest::restock));
    }

    @Test
    void everyFeatureNeedsACaller() {
        assertThat(List.of("/api/returns/search", "/api/support/queries/search", "/api/payouts/search",
                "/api/payouts/earnings/search"))
                .allSatisfy(path -> webTestClient.post().uri(path).bodyValue(Map.of()).exchange()
                        .expectStatus().isUnauthorized());
        webTestClient.get().uri("/api/payouts/balance").exchange().expectStatus().isUnauthorized();
    }

    private WebTestClient.ResponseSpec post(String path, String body) {
        return webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post().uri(path)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange();
    }

    @Test
    void exportsAnswerWithCsvFilesBuiltFromTheSearches() {
        when(payoutService.payouts(any(), isNull(), any())).thenReturn(Mono.just(PageResponse.of(List.of(
                new PayoutResponse(TestData.PRODUCT_A, TestData.VENDOR_A, new BigDecimal("90.00"),
                        new BigDecimal("100.00"), BigDecimal.TEN, "INR", 1, "UTR, 42", "=note", TestData.ADMIN_ID,
                        TestData.NOW)), 0, 100, 1)));
        when(payoutService.earnings(any(), isNull(), any(), any()))
                .thenReturn(Mono.just(PageResponse.of(List.of(), 0, 100, 0)));
        when(fulfilmentService.list(any(), any(), any())).thenReturn(Mono.just(PageResponse.of(List.of(), 0, 100, 0)));
        when(queryService.list(any(), any(), any(), any())).thenReturn(Mono.just(PageResponse.of(List.of(
                new OrderSummaryResponse(TestData.PRODUCT_A, "ORD-1", TestData.USER_ID, OrderStatus.CONFIRMED, null,
                        new BigDecimal("548.00"), "INR", 1, "Earbuds", null, null, TestData.NOW, TestData.NOW)),
                0, 100, 1)));

        post("/api/payouts/export", "{\"page\":3,\"size\":1}").expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith("text/csv")
                .expectHeader().valueEquals("X-Export-Truncated", "false")
                .expectBody(String.class).value(csv -> assertThat(csv)
                        .startsWith("payoutId,vendorId,amount,").contains(",\"UTR, 42\",'=note,"));
        post("/api/orders/export", "{}").expectStatus().isOk()
                .expectBody(String.class).value(csv -> assertThat(csv.lines()).hasSize(2)
                        .last().asString().startsWith("ORD-1,"));
        assertThat(List.of("/api/payouts/earnings/export", "/api/fulfilments/export"))
                .allSatisfy(path -> webTestClient.mutateWith(GatewayHeaders.admin(TestData.ADMIN_ID)).post()
                        .uri(path).exchange().expectStatus().isOk()
                        .expectBody(String.class).value(csv -> assertThat(csv.lines()).hasSize(1)));
        post("/api/orders/export", "{\"filters\":{\"status\":[\"NOPE\"]}}").expectStatus().isBadRequest();
        webTestClient.post().uri("/api/orders/export").exchange().expectStatus().isUnauthorized();
    }
}
