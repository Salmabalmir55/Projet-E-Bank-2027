package net.balmir.creditservice.telegram;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Demande preparee par le bot, en attente de confirmation explicite du client.
 * Ce n'est PAS une demande de credit: tant qu'elle n'est pas confirmee, rien n'existe
 * dans credit_request. Une seule par chat; elle expire.
 */
@Entity
@Table(name = "pending_credit_request")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PendingCreditRequest {

    @Id
    private Long chatId;

    @Column(nullable = false, length = 40)
    private String confirmationToken;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int durationMonths;

    @Column(nullable = false)
    private Instant expiresAt;
}
