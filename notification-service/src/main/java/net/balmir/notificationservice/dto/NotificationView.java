package net.balmir.notificationservice.dto;

import net.balmir.notificationservice.entities.Notification;

import java.time.Instant;

public record NotificationView(Long id, String reference, String decision, String message, Instant createdAt, boolean read) {

    public static NotificationView from(Notification n) {
        return new NotificationView(n.getId(), n.getReference(), n.getDecision(), n.getMessage(), n.getCreatedAt(), n.isRead());
    }
}
