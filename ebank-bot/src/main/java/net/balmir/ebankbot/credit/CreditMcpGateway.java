package net.balmir.ebankbot.credit;

import java.math.BigDecimal;
import java.util.List;

/** Acces aux outils MCP de credit-service. Le chatId vient toujours de Telegram, jamais de l'IA. */
public interface CreditMcpGateway {

    record Result(boolean ok, String message, String data) {}

    record Summary(String reference, BigDecimal amount, int durationMonths, String status,
                   String createdAt, String decisionReason) {}

    record RequestsResult(boolean ok, String message, List<Summary> requests) {}

    Result link(String code, long chatId);

    Result prepare(long chatId, BigDecimal amount, int durationMonths);

    Result confirm(long chatId, String confirmationToken);

    Result cancel(long chatId);

    /** Suivi: demandes du client lie a ce chat (reference facultative). */
    RequestsResult myRequests(long chatId, String reference);
}
