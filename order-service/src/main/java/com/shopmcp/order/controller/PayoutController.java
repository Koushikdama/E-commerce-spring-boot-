package com.shopmcp.order.controller;

import com.shopmcp.order.config.OpenApiConfig;
import com.shopmcp.order.dto.request.CreatePayoutRequest;
import com.shopmcp.order.dto.request.EarningSearchFilters;
import com.shopmcp.order.dto.request.PageRequest;
import com.shopmcp.order.dto.request.PayoutSearchFilters;
import com.shopmcp.order.dto.request.SearchRequest;
import com.shopmcp.order.dto.response.BalanceResponse;
import com.shopmcp.order.dto.response.EarningResponse;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.dto.response.PayoutResponse;
import com.shopmcp.order.security.CurrentUserResolver;
import com.shopmcp.order.service.PayoutService;
import com.shopmcp.order.web.CsvExporter;
import com.shopmcp.order.web.CsvTable;
import com.shopmcp.order.web.PageQuery;
import com.shopmcp.order.web.Paging;
import com.shopmcp.order.web.SortQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/payouts")
@Tag(name = "Payouts", description = "Vendor earnings, commission and payouts")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class PayoutController {

    private static final String CREATED_AT = "createdAt";
    private static final CsvTable<PayoutResponse> PAYOUTS_CSV = CsvTable.<PayoutResponse>create()
            .column("payoutId", PayoutResponse::id)
            .column("vendorId", PayoutResponse::vendorId)
            .column("amount", PayoutResponse::amount)
            .column("gross", PayoutResponse::gross)
            .column("commission", PayoutResponse::commission)
            .column("currency", PayoutResponse::currency)
            .column("earningCount", PayoutResponse::earningCount)
            .column("reference", PayoutResponse::reference)
            .column("note", PayoutResponse::note)
            .column("paidBy", PayoutResponse::paidBy)
            .column("createdAt", PayoutResponse::createdAt);
    private static final CsvTable<EarningResponse> EARNINGS_CSV = CsvTable.<EarningResponse>create()
            .column("earningId", EarningResponse::id)
            .column("vendorId", EarningResponse::vendorId)
            .column("orderNumber", EarningResponse::orderNumber)
            .column("orderId", EarningResponse::orderId)
            .column("productName", EarningResponse::productName)
            .column("gross", EarningResponse::gross)
            .column("commissionPercent", EarningResponse::commissionPercent)
            .column("commission", EarningResponse::commission)
            .column("net", EarningResponse::net)
            .column("currency", EarningResponse::currency)
            .column("status", EarningResponse::status)
            .column("availableAt", EarningResponse::availableAt)
            .column("payoutId", EarningResponse::payoutId)
            .column("createdAt", EarningResponse::createdAt);

    private final CurrentUserResolver currentUserResolver;
    private final PayoutService payoutService;
    private final CsvExporter csvExporter;
    private final Paging paging;

    public PayoutController(CurrentUserResolver currentUserResolver, PayoutService payoutService,
                            CsvExporter csvExporter,
                            Paging paging) {
        this.currentUserResolver = currentUserResolver;
        this.payoutService = payoutService;
        this.csvExporter = csvExporter;
        this.paging = paging;
    }

    @GetMapping("/balance")
    @Operation(summary = "My store balance",
            description = "What the caller's shop is owed now, what is still in the return period, and what was paid.")
    public Mono<BalanceResponse> balance() {
        return currentUserResolver.currentUser().flatMap(payoutService::ownBalance);
    }

    @PostMapping("/balances/search")
    @Operation(summary = "Balances of all stores", description = "Highest unpaid amount first.")
    public Mono<PageResponse<BalanceResponse>> searchBalances(
            @Valid @RequestBody(required = false) PageRequest body) {
        PageRequest request = PageRequest.orEmpty(body);
        return payoutService.balances(paging.of(request.page(), request.size()));
    }

    @PostMapping("/earnings/search")
    @Operation(summary = "Search earnings",
            description = "One line per delivered item, newest first. With payouts:read, every shop; otherwise the "
                    + "caller's own.")
    public Mono<PageResponse<EarningResponse>> searchEarnings(
            @Valid @RequestBody(required = false) SearchRequest<EarningSearchFilters> body) {
        SearchRequest<EarningSearchFilters> request = SearchRequest.orEmpty(body);
        PageQuery page = paging.of(request.page(), request.size());
        return findEarnings(request, page);
    }

    @PostMapping(value = "/earnings/export", produces = CsvExporter.TEXT_CSV_VALUE)
    @Operation(summary = "Export earnings as CSV",
            description = "The lines POST /api/payouts/earnings/search would return." + CsvExporter.DESCRIPTION)
    public Mono<ResponseEntity<String>> exportEarnings(
            @Valid @RequestBody(required = false) SearchRequest<EarningSearchFilters> body) {
        SearchRequest<EarningSearchFilters> request = SearchRequest.orEmpty(body);
        return csvExporter.export("earnings", EARNINGS_CSV, page -> findEarnings(request, page));
    }

    @PostMapping("/search")
    @Operation(summary = "Search payouts",
            description = "Newest first. With payouts:read, every shop; otherwise the caller's own.")
    public Mono<PageResponse<PayoutResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<PayoutSearchFilters> body) {
        SearchRequest<PayoutSearchFilters> request = SearchRequest.orEmpty(body);
        PageQuery page = paging.of(request.page(), request.size());
        return findPayouts(request, page);
    }

    @PostMapping(value = "/export", produces = CsvExporter.TEXT_CSV_VALUE)
    @Operation(summary = "Export payouts as CSV",
            description = "The payouts POST /api/payouts/search would return." + CsvExporter.DESCRIPTION)
    public Mono<ResponseEntity<String>> export(
            @Valid @RequestBody(required = false) SearchRequest<PayoutSearchFilters> body) {
        SearchRequest<PayoutSearchFilters> request = SearchRequest.orEmpty(body);
        return csvExporter.export("payouts", PAYOUTS_CSV, page -> findPayouts(request, page));
    }

    @GetMapping("/{payoutId}")
    @Operation(summary = "Get a payout")
    public Mono<PayoutResponse> get(@PathVariable String payoutId) {
        String id = QueryParams.uuid(payoutId, "payoutId");
        return currentUserResolver.currentUser().flatMap(user -> payoutService.get(user, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record a payout",
            description = "Marks everything the shop is owed now as paid. It records the payment and moves no money.")
    public Mono<PayoutResponse> pay(@Valid @RequestBody CreatePayoutRequest request) {
        return currentUserResolver.currentUser().flatMap(user -> payoutService.pay(user, request));
    }

    private Mono<PageResponse<EarningResponse>> findEarnings(SearchRequest<EarningSearchFilters> request,
                                                             PageQuery page) {
        EarningSearchFilters filters = request.filtersOr(EarningSearchFilters.NONE);
        SortQuery.requireNewestFirst(request.sort(), CREATED_AT);
        return currentUserResolver.currentUser()
                .flatMap(user -> payoutService.earnings(user, filters.vendorId(), filters.status(), page));
    }

    private Mono<PageResponse<PayoutResponse>> findPayouts(SearchRequest<PayoutSearchFilters> request,
                                                           PageQuery page) {
        String vendorId = request.filtersOr(PayoutSearchFilters.NONE).vendorId();
        SortQuery.requireNewestFirst(request.sort(), CREATED_AT);
        return currentUserResolver.currentUser()
                .flatMap(user -> payoutService.payouts(user, vendorId, page));
    }
}
