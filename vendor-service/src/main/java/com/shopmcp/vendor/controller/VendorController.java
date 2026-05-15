package com.shopmcp.vendor.controller;

import com.shopmcp.vendor.config.OpenApiConfig;
import com.shopmcp.vendor.dto.request.ApplyVendorRequest;
import com.shopmcp.vendor.dto.request.SearchRequest;
import com.shopmcp.vendor.dto.request.UpdateVendorProfileRequest;
import com.shopmcp.vendor.dto.request.VendorSearchFilters;
import com.shopmcp.vendor.dto.response.PageResponse;
import com.shopmcp.vendor.dto.response.VendorDetailResponse;
import com.shopmcp.vendor.dto.response.VendorResponse;
import com.shopmcp.vendor.security.AccessScope;
import com.shopmcp.vendor.security.CurrentUserResolver;
import com.shopmcp.vendor.service.VendorModerationService;
import com.shopmcp.vendor.service.VendorService;
import com.shopmcp.vendor.validation.ValidationPatterns;
import com.shopmcp.vendor.web.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping(VendorController.BASE_PATH)
@Tag(name = "vendors", description = "Store directory and the caller's own vendor profile")
public class VendorController {

    public static final String BASE_PATH = "/api/vendors";
    public static final String ME_PATH = BASE_PATH + "/me";

    private final VendorService vendorService;
    private final VendorModerationService vendorModerationService;
    private final CurrentUserResolver currentUserResolver;
    private final Paging paging;

    public VendorController(VendorService vendorService, VendorModerationService vendorModerationService,
                            CurrentUserResolver currentUserResolver, Paging paging) {
        this.vendorService = vendorService;
        this.vendorModerationService = vendorModerationService;
        this.currentUserResolver = currentUserResolver;
        this.paging = paging;
    }

    @PostMapping("/search")
    @Operation(summary = "Search stores",
            description = "Approved stores by phrase, sorted by store name. With vendors:read, every status, the "
                    + "status and application time filters, sorting by createdAt or storeName, and private fields.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    public Mono<PageResponse<VendorDetailResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<VendorSearchFilters> body) {
        SearchRequest<VendorSearchFilters> request = SearchRequest.orEmpty(body);
        return currentUserResolver.hasScope(AccessScope.ALL)
                .flatMap(fullView -> fullView
                        ? vendorModerationService.search(request)
                        : vendorService.listApproved(request.filtersOr(VendorSearchFilters.NONE).phrase(),
                                paging.of(request.page(), request.size())));
    }

    @GetMapping("/{vendorId}")
    @Operation(summary = "Store page",
            description = "Unknown or non-approved vendors return 404; with vendors:read any status, private "
                    + "fields and the status history")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    public Mono<VendorDetailResponse> getById(
            @PathVariable @Pattern(regexp = ValidationPatterns.UUID, message = ValidationPatterns.UUID_MESSAGE)
            String vendorId) {
        return currentUserResolver.hasScope(AccessScope.ALL)
                .flatMap(fullView -> fullView
                        ? vendorModerationService.get(vendorId)
                        : vendorService.getApproved(vendorId));
    }

    @PostMapping("/apply")
    @Operation(summary = "Apply to become a vendor", description = "Creates or re-submits the caller's application")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    public Mono<ResponseEntity<VendorResponse>> apply(@Valid @RequestBody ApplyVendorRequest request) {
        return currentUserResolver.currentUser()
                .flatMap(user -> vendorService.apply(user, request))
                .map(response -> ResponseEntity.created(URI.create(ME_PATH)).body(response));
    }

    @GetMapping("/me")
    @Operation(summary = "My vendor profile", description = "The caller's application or store in any status")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    public Mono<VendorResponse> getMine() {
        return currentUserResolver.currentUser().flatMap(vendorService::getMine);
    }

    @PutMapping("/me")
    @Operation(summary = "Update my store profile", description = "Approved vendors only, GSTIN is not editable")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    public Mono<VendorResponse> updateMine(@Valid @RequestBody UpdateVendorProfileRequest request) {
        return currentUserResolver.currentUser().flatMap(user -> vendorService.updateMine(user, request));
    }
}
