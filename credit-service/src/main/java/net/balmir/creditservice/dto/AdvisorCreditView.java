package net.balmir.creditservice.dto;

import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Representation d'une demande renvoyee au conseiller (avec le client et l'auteur de la decision). */
public record AdvisorCreditView(
        String reference,
        String customerId,
        BigDecimal amount,
        int durationMonths,
        CreditStatus status,
        Channel channel,
        Instant createdAt,
        Instant decidedAt,
        String decisionReason,
        String decidedBy) {

    public static AdvisorCreditView from(CreditRequest request) {
        return new AdvisorCreditView(
                request.getReference(),
                request.getCustomerId(),
                request.getAmount(),
                request.getDurationMonths(),
                request.getStatus(),
                request.getChannel(),
                request.getCreatedAt(),
                request.getDecidedAt(),
                request.getDecisionReason(),
                request.getDecidedBy());
    }
}
