package net.balmir.notificationservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;

/** Evenement credit.request.decided publie par credit-service (champs inconnus ignores). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DecisionEvent(
        String eventId,
        String type,
        String reference,
        String customerId,
        BigDecimal amount,
        Integer durationMonths,
        String status,
        String decisionReason,
        Instant occurredAt) {
}
