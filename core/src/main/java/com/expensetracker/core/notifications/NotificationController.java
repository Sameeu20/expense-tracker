package com.expensetracker.core.notifications;

import com.expensetracker.core.shared.CurrentUser;
import com.expensetracker.core.shared.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController {

    record NotificationResponse(UUID id, String type, String title, String body, String link, Instant createdAt,
            boolean read) {

        static NotificationResponse of(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                    n.getCreatedAt(), n.getReadAt() != null);
        }
    }

    private static final int LIMIT = 50;

    private final NotificationRepository notifications;
    private final Clock clock;

    NotificationController(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    /** The newest 50, optionally unread only. */
    @GetMapping
    @Transactional(readOnly = true)
    List<NotificationResponse> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        UUID userId = CurrentUser.id(jwt);
        PageRequest page = PageRequest.of(0, LIMIT);
        return (unreadOnly
                ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, page)
                : notifications.findByUserIdOrderByCreatedAtDesc(userId, page))
                .stream().map(NotificationResponse::of).toList();
    }

    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    Map<String, Long> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("count", notifications.countByUserIdAndReadAtIsNull(CurrentUser.id(jwt)));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        notifications.findByIdAndUserId(id, CurrentUser.id(jwt))
                .orElseThrow(() -> new NotFoundException("Notification"))
                .markRead(clock.instant());
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notifications.markAllRead(CurrentUser.id(jwt), clock.instant());
    }
}
