package net.balmir.ebankbot.credit;

import java.math.BigDecimal;

/** Acces aux outils MCP de credit-service. Le chatId vient toujours de Telegram, jamais de l'IA. */
public interface CreditMcpGateway {

    record Result(boolean ok, String message, String data) {}

    Result link(String code, long chatId);

    Result prepare(long chatId, BigDecimal amount, int durationMonths);

    Result confirm(long chatId, String confirmationToken);

    Result cancel(long chatId);
}
