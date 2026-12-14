package net.balmir.creditservice.telegram;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Lien entre un compte Telegram (chatId) et l'identite verifiee d'un client E-Bank (sub Keycloak). */
@Entity
@Table(name = "telegram_link")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TelegramLink {

    @Id
    private Long chatId;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false)
    private Instant linkedAt;
}
