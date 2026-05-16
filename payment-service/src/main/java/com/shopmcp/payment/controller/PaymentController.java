package com.shopmcp.payment.controller;

import com.shopmcp.payment.config.OpenApiConfig;
import com.shopmcp.payment.dto.request.PaymentSearchFilters;
import com.shopmcp.payment.dto.request.SearchRequest;
import com.shopmcp.payment.dto.response.PageResponse;
import com.shopmcp.payment.dto.response.PaymentResponse;
import com.shopmcp.payment.security.AccessScope;
import com.shopmcp.payment.security.CurrentUserResolver;
import com.shopmcp.payment.service.PaymentQueryService;
import com.shopmcp.payment.validation.ValidationPatterns;
import com.shopmcp.payment.web.CsvExporter;
import com.shopmcp.payment.web.CsvTable;
import com.shopmcp.payment.web.PageQuery;
import com.shopmcp.payment.web.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/payments")
@Tag(name = "payments")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class PaymentController {

    private static final CsvTable<PaymentResponse> PAYMENTS_CSV = CsvTable.<PaymentResponse>create()
            .column("paymentId", PaymentResponse::id)
            .column("orderId", PaymentResponse::orderId)
            .column("userId", PaymentResponse::userId)
            .column("amount", PaymentResponse::amount)
            .column("currency", PaymentResponse::currency)
            .column("method", PaymentResponse::method)
            .column("status", PaymentResponse::status)
            .column("failureCode", PaymentResponse::failureCode)
            .column("providerReference", PaymentResponse::providerReference)
            .column("cardBrand", PaymentResponse::cardBrand)
            .column("cardLast4", PaymentResponse::cardLast4)
            .column("upiIdMasked", PaymentResponse::upiIdMasked)
            .column("refundedAmount", PaymentResponse::refundedAmount)
            .column("refundedAt", PaymentResponse::refundedAt)
            .column("createdAt", PaymentResponse::createdAt);

    private final PaymentQueryService queryService;
    private final CurrentUserResolver currentUserResolver;
    private final CsvExporter csvExporter;
    private final Paging paging;

    public PaymentController(PaymentQueryService queryService, CurrentUserResolver currentUserResolver,
                             CsvExporter csvExporter,
                             Paging paging) {
        this.queryService = queryService;
        this.currentUserResolver = currentUserResolver;
        this.csvExporter = csvExporter;
        this.paging = paging;
    }

    @PostMapping("/search")
    @Operation(summary = "Search payments",
            description = "With payments:read: the payment ledger with status, order, user and date range filters, "
                    + "paged and sorted. Otherwise: the caller's own payments, all or of one order (orderId), newest "
                    + "first, paged; the other filters and sort are ignored.")
    @ApiResponse(responseCode = "200", description = "A page of payments, possibly empty")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED")
    public Mono<PageResponse<PaymentResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<PaymentSearchFilters> body) {
        SearchRequest<PaymentSearchFilters> request = SearchRequest.orEmpty(body);
        return currentUserResolver.currentUser()
                .flatMap(user -> user.hasScope(AccessScope.ALL)
                        ? queryService.search(request, paging.of(request.page(), request.size()))
                        : listOwn(user.userId(), request, paging.of(request.page(), request.size())));
    }

    @PostMapping(value = "/export", produces = CsvExporter.TEXT_CSV_VALUE)
    @Operation(summary = "Export payments as CSV",
            description = "The payments POST /api/payments/search would return." + CsvExporter.DESCRIPTION)
    public Mono<ResponseEntity<String>> export(
            @Valid @RequestBody(required = false) SearchRequest<PaymentSearchFilters> body) {
        SearchRequest<PaymentSearchFilters> request = SearchRequest.orEmpty(body);
        return currentUserResolver.currentUser()
                .flatMap(user -> csvExporter.export("payments", PAYMENTS_CSV,
                        page -> user.hasScope(AccessScope.ALL)
                                ? queryService.search(request, page)
                                : listOwn(user.userId(), request, page)));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get a payment",
            description = "One payment with its refunds. With payments:read any payment, including userId; "
                    + "otherwise only the caller's own payments.")
    @ApiResponse(responseCode = "200", description = "The payment")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED")
    @ApiResponse(responseCode = "404", description = "PAYMENT_NOT_FOUND")
    public Mono<PaymentResponse> getById(
            @PathVariable @Pattern(regexp = ValidationPatterns.UUID) String paymentId) {
        return currentUserResolver.currentUser()
                .flatMap(user -> user.hasScope(AccessScope.ALL)
                        ? queryService.findById(paymentId)
                        : queryService.findOwnById(user.userId(), paymentId));
    }

    private Mono<PageResponse<PaymentResponse>> listOwn(String userId, SearchRequest<PaymentSearchFilters> request,
                                                        PageQuery page) {
        String orderId = request.filtersOr(PaymentSearchFilters.NONE).orderId();
        if (orderId == null) {
            return queryService.findOwn(userId, page);
        }
        return queryService.findOwnByOrder(userId, orderId, page);
    }
}
