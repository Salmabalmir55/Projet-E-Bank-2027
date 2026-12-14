package net.balmir.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "credit_request", indexes = @Index(name = "idx_credit_request_customer", columnList = "customerId"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CreditRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Reference communiquee au client, par exemple CR-20261214-7K3QX9. */
    @Column(nullable = false, unique = true, length = 24)
    private String reference;

    /** Identifiant du client (identite verifiee). */
    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CreditStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel;

    @Column(nullable = false)
    private Instant createdAt;

    /** Renseignes quand le conseiller traite la demande; conserves ensuite. */
    private Instant decidedAt;

    @Column(length = 500)
    private String decisionReason;

    private String decidedBy;

    /** Verrouillage optimiste: deux conseillers ne peuvent pas decider en meme temps. */
    @Version
    private Long version;
}
