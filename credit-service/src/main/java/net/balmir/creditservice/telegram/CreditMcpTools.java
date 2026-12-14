package net.balmir.creditservice.telegram;

import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.entities.CreditRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Outils MCP du bot Telegram. L'identite n'est JAMAIS deduite de ce que dit l'utilisateur: elle est
 * retrouvee cote serveur a partir du chat Telegram lie a un client authentifie (voir TelegramService).
 * Le depot se fait en deux temps: prepareCreditRequest ne cree rien, confirmCreditRequest cree.
 */
@Component
@RequiredArgsConstructor
public class CreditMcpTools {

    private final TelegramService telegram;

    public record ToolResult(boolean ok, String message, String data) {
        static ToolResult ok(String message, String data) { return new ToolResult(true, message, data); }
        static ToolResult error(String message) { return new ToolResult(false, message, null); }
    }

    @McpTool(name = "linkTelegramAccount",
            description = "Lie le compte Telegram (chatId) au client E-Bank qui a genere le code de liaison dans son espace connecte")
    public ToolResult linkTelegramAccount(
            @McpToolParam(description = "Code de liaison affiche dans l'espace client") String code,
            @McpToolParam(description = "Identifiant du chat Telegram") long telegramChatId) {
        try {
            telegram.link(code, telegramChatId);
            return ToolResult.ok("Compte Telegram lie a votre identite E-Bank.", null);
        } catch (IllegalArgumentException e) {
            return ToolResult.error(e.getMessage());
        }
    }

    @McpTool(name = "prepareCreditRequest",
            description = "Etape 1 du depot d'une demande de credit: valide montant et duree et renvoie un jeton de confirmation. Ne cree AUCUNE demande.")
    public ToolResult prepareCreditRequest(
            @McpToolParam(description = "Identifiant du chat Telegram") long telegramChatId,
            @McpToolParam(description = "Montant souhaite") BigDecimal amount,
            @McpToolParam(description = "Duree en mois") int durationMonths) {
        try {
            TelegramService.Prepared p = telegram.prepare(telegramChatId, amount, durationMonths);
            return ToolResult.ok("Demande preparee, en attente de confirmation explicite du client.", p.confirmationToken());
        } catch (IllegalArgumentException e) {
            return ToolResult.error(e.getMessage());
        }
    }

    @McpTool(name = "confirmCreditRequest",
            description = "Etape 2: a appeler UNIQUEMENT apres confirmation explicite du client. Cree la demande et renvoie sa reference.")
    public ToolResult confirmCreditRequest(
            @McpToolParam(description = "Identifiant du chat Telegram") long telegramChatId,
            @McpToolParam(description = "Jeton renvoye par prepareCreditRequest") String confirmationToken) {
        try {
            CreditRequest r = telegram.confirm(telegramChatId, confirmationToken);
            return ToolResult.ok("Demande enregistree.", r.getReference());
        } catch (IllegalArgumentException e) {
            return ToolResult.error(e.getMessage());
        }
    }

    /** Vue d'une demande renvoyee au bot: aucune information sur un autre client ni sur le conseiller. */
    public record RequestSummary(String reference, BigDecimal amount, int durationMonths, String status,
                                 Instant createdAt, Instant decidedAt, String decisionReason) {
        static RequestSummary from(CreditRequest r) {
            return new RequestSummary(r.getReference(), r.getAmount(), r.getDurationMonths(), r.getStatus().name(),
                    r.getCreatedAt(), r.getDecidedAt(), r.getDecisionReason());
        }
    }

    public record RequestsResult(boolean ok, String message, List<RequestSummary> requests) {}

    static final int MAX_LISTED = 10;

    @McpTool(name = "myCreditRequests",
            description = "Suivi: etat des demandes de credit du client lie a ce compte Telegram (statut, decision et motif). "
                    + "Sans reference: les 10 plus recentes. Ne renvoie jamais les demandes d'un autre client.")
    public RequestsResult myCreditRequests(
            @McpToolParam(description = "Identifiant du chat Telegram") long telegramChatId,
            @McpToolParam(description = "Reference d'une demande precise (facultatif)", required = false) String reference) {
        try {
            // requestsOf ne retourne que les demandes du client lie a ce chat: pas de fuite possible
            // meme si la reference demandee appartient a quelqu'un d'autre (elle sera simplement introuvable).
            List<CreditRequest> own = telegram.requestsOf(telegramChatId);
            boolean specific = reference != null && !reference.isBlank();
            List<RequestSummary> found = own.stream()
                    .filter(r -> !specific || r.getReference().equalsIgnoreCase(reference.trim()))
                    .limit(MAX_LISTED)
                    .map(RequestSummary::from)
                    .toList();
            if (specific && found.isEmpty()) {
                return new RequestsResult(false, "Aucune demande avec cette reference sur votre compte.", List.of());
            }
            return new RequestsResult(true, found.isEmpty() ? "Vous n'avez pas encore de demande." : "ok", found);
        } catch (IllegalArgumentException e) {
            return new RequestsResult(false, e.getMessage(), List.of());
        }
    }

    @McpTool(name = "cancelCreditRequest", description = "Annule la demande preparee mais non confirmee")
    public ToolResult cancelCreditRequest(@McpToolParam(description = "Identifiant du chat Telegram") long telegramChatId) {
        telegram.cancel(telegramChatId);
        return ToolResult.ok("Demande annulee.", null);
    }
}
