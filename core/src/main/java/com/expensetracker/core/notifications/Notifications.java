package com.expensetracker.core.notifications;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The notifications module's API for other modules. */
@Service
public class Notifications {

    private final NotificationRepository notifications;
    private final Clock clock;

    Notifications(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Adds a message to the user's in-app inbox.
     *
     * @param type  a stable machine name such as {@code BUDGET_THRESHOLD}
     * @param link  an app path to open, or {@code null}
     */
    @Transactional
    public void inApp(UUID userId, String type, String title, String body, String link) {
        notifications.save(new Notification(userId, type, title, body, link, clock.instant()));
    }
}
