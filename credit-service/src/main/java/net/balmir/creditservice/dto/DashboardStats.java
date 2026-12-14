package net.balmir.creditservice.dto;

import java.time.Instant;

/**
 * Indicateurs du tableau de bord conseiller sur une periode (date de depot).
 * averageDecisionDelayHours est null tant qu'aucune demande de la periode n'est traitee.
 */
public record DashboardStats(
        Instant from,
        Instant to,
        long total,
        long pending,
        long accepted,
        long refused,
        Double averageDecisionDelayHours) {
}
