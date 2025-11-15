package com.shopmcp.product.controller;

import com.shopmcp.product.config.OpenApiConfig;
import com.shopmcp.product.dto.request.ReviewSearchFilters;
import com.shopmcp.product.dto.request.SearchRequest;
import com.shopmcp.product.dto.request.UpdateReviewStatusRequest;
import com.shopmcp.product.dto.response.PageResponse;
import com.shopmcp.product.dto.response.ReviewResponse;
import com.shopmcp.product.security.CurrentUserResolver;
import com.shopmcp.product.service.ReviewModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "review-moderation")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class ReviewModerationController {

    private static final String REVIEW_ID = "reviewId";

    private final ReviewModerationService reviewModerationService;
    private final CurrentUserResolver currentUserResolver;

    public ReviewModerationController(ReviewModerationService reviewModerationService,
                                      CurrentUserResolver currentUserResolver) {
        this.reviewModerationService = reviewModerationService;
        this.currentUserResolver = currentUserResolver;
    }

    @PostMapping("/search")
    @Operation(summary = "Search reviews",
            description = "With reviews:moderate, reviews of every store including the author; otherwise the reviews "
                    + "of the caller's own store. Newest first, hidden ones included.")
    public Mono<PageResponse<ReviewResponse>> search(
            @Valid @RequestBody(required = false) SearchRequest<ReviewSearchFilters> body) {
        SearchRequest<ReviewSearchFilters> request = SearchRequest.orEmpty(body);
        return currentUserResolver.currentUser().flatMap(user -> reviewModerationService.search(user, request));
    }

    @PatchMapping("/{reviewId}/status")
    @Operation(summary = "Hide or show a review", description = "A reason is required to hide a review.")
    public Mono<ReviewResponse> changeStatus(@PathVariable String reviewId,
                                             @Valid @RequestBody UpdateReviewStatusRequest request) {
        return PathIds.uuid(REVIEW_ID, reviewId)
                .flatMap(id -> currentUserResolver.currentUser()
                        .flatMap(user -> reviewModerationService.changeStatus(user, id, request)));
    }
}
