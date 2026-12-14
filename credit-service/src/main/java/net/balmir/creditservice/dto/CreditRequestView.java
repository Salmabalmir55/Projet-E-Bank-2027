package net.balmir.creditservice.dto;

import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Representation d'une demande renvoyee par l'API. */
public record CreditRequestView(
        String reference,
        BigDecimal amount,
        int durationMonths,
        CreditStatus status,
        Channel channel,
        Instant createdAt) {

    public static CreditRequestView from(CreditRequest request) {
        return new CreditRequestView(
                request.getReference(),
                request.getAmount(),
                request.getDurationMonths(),
                request.getStatus(),
                request.getChannel(),
                request.getCreatedAt());
    }
}
