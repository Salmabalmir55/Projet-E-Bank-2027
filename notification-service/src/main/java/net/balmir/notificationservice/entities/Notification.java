package net.balmir.notificationservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "notification",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_event_id", columnNames = "eventId"),
        indexes = @Index(name = "idx_notification_customer", columnList = "customerId"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Identifiant de l'evenement Kafka d'origine. La contrainte d'unicite est le garde-fou
     * d'idempotence: un meme evenement rejoue ne peut jamais creer une 2e notification.
     */
    @Column(nullable = false, updatable = false, length = 64)
    private String eventId;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false, length = 24)
    private String reference;

    @Column(nullable = false, length = 20)
    private String decision;

    @Column(nullable = false, length = 600)
    private String message;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(name = "is_read", nullable = false)
    private boolean read;
}
