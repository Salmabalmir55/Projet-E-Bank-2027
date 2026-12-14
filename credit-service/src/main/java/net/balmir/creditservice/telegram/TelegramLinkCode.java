package net.balmir.creditservice.telegram;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Code a usage unique genere depuis la session authentifiee du client, a envoyer au bot. */
@Entity
@Table(name = "telegram_link_code")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TelegramLinkCode {

    @Id
    @Column(length = 16)
    private String code;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false)
    private Instant expiresAt;
}
