package net.balmir.creditservice.events;

import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Evenement publie sur Kafka. eventId est unique par evenement: les consommateurs
 * s'en servent pour ignorer un evenement rejoue (idempotence).
 */
public record CreditEvent(
        String eventId,
        EventType type,
        String reference,
        String customerId,
        BigDecimal amount,
        int durationMonths,
        CreditStatus status,
        String decisionReason,
        Instant occurredAt) {

    public enum EventType { CREDIT_REQUEST_CREATED, CREDIT_REQUEST_DECIDED }

    public static CreditEvent created(CreditRequest r) {
        return of(EventType.CREDIT_REQUEST_CREATED, r, r.getCreatedAt());
    }

    public static CreditEvent decided(CreditRequest r) {
        return of(EventType.CREDIT_REQUEST_DECIDED, r, r.getDecidedAt());
    }

    private static CreditEvent of(EventType type, CreditRequest r, Instant occurredAt) {
        return new CreditEvent(UUID.randomUUID().toString(), type, r.getReference(), r.getCustomerId(),
                r.getAmount(), r.getDurationMonths(), r.getStatus(), r.getDecisionReason(), occurredAt);
    }
}
