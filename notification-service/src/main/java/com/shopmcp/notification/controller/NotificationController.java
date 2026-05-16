package com.shopmcp.notification.controller;

import com.shopmcp.notification.dto.request.NotificationSearchRequest;
import com.shopmcp.notification.dto.response.MarkAllReadResponse;
import com.shopmcp.notification.dto.response.NotificationResponse;
import com.shopmcp.notification.dto.response.PageResponse;
import com.shopmcp.notification.dto.response.UnreadCountResponse;
import com.shopmcp.notification.security.CurrentUserResolver;
import com.shopmcp.notification.service.NotificationService;
import com.shopmcp.notification.validation.ValidationPatterns;
import com.shopmcp.notification.web.PageQuery;
import com.shopmcp.notification.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final CurrentUserResolver currentUserResolver;
    private final Paging paging;

    public NotificationController(NotificationService notificationService, CurrentUserResolver currentUserResolver,
                                  Paging paging) {
        this.notificationService = notificationService;
        this.currentUserResolver = currentUserResolver;
        this.paging = paging;
    }

    @PostMapping("/search")
    public Mono<PageResponse<NotificationResponse>> search(
            @Valid @RequestBody(required = false) NotificationSearchRequest body) {
        NotificationSearchRequest request = NotificationSearchRequest.orEmpty(body);
        PageQuery pageQuery = paging.of(request.page(), request.size());
        return currentUserResolver.currentUserId()
                .flatMap(userId -> notificationService.list(userId, request.onlyUnread(), pageQuery));
    }

    @GetMapping("/unread-count")
    public Mono<UnreadCountResponse> unreadCount() {
        return currentUserResolver.currentUserId().flatMap(notificationService::countUnread);
    }

    @PatchMapping("/{notificationId}/read")
    public Mono<NotificationResponse> markRead(
            @PathVariable
            @Pattern(regexp = ValidationPatterns.UUID, message = ValidationPatterns.UUID_MESSAGE)
            String notificationId) {
        return currentUserResolver.currentUserId()
                .flatMap(userId -> notificationService.markRead(userId, notificationId));
    }

    @PatchMapping("/read-all")
    public Mono<MarkAllReadResponse> markAllRead() {
        return currentUserResolver.currentUserId().flatMap(notificationService::markAllRead);
    }
}
