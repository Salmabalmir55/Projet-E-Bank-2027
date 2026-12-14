package net.balmir.ebankbot.credit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Appelle directement les outils MCP de credit-service (sans passer par le modele de langage). */
@Component
class McpCreditGateway implements CreditMcpGateway {

    private final List<McpSyncClient> clients;
    private final ObjectMapper json = new ObjectMapper();
    private volatile McpSyncClient creditClient;

    McpCreditGateway(List<McpSyncClient> clients) {
        this.clients = clients;
    }

    @Override
    public Result link(String code, long chatId) {
        return call("linkTelegramAccount", Map.of("code", code, "telegramChatId", chatId));
    }

    @Override
    public Result prepare(long chatId, BigDecimal amount, int durationMonths) {
        return call("prepareCreditRequest", Map.of("telegramChatId", chatId, "amount", amount, "durationMonths", durationMonths));
    }

    @Override
    public Result confirm(long chatId, String confirmationToken) {
        return call("confirmCreditRequest", Map.of("telegramChatId", chatId, "confirmationToken", confirmationToken));
    }

    @Override
    public Result cancel(long chatId) {
        return call("cancelCreditRequest", Map.of("telegramChatId", chatId));
    }

    @Override
    public RequestsResult myRequests(long chatId, String reference) {
        Map<String, Object> args = new HashMap<>();
        args.put("telegramChatId", chatId);
        if (reference != null && !reference.isBlank()) args.put("reference", reference);
        try {
            JsonNode node = json.readTree(callText("myCreditRequests", args));
            List<Summary> list = new ArrayList<>();
            for (JsonNode r : node.path("requests")) {
                list.add(new Summary(r.path("reference").asText(), new BigDecimal(r.path("amount").asText("0")),
                        r.path("durationMonths").asInt(), r.path("status").asText(),
                        r.path("createdAt").asText(""), r.path("decisionReason").isNull() ? null : r.path("decisionReason").asText(null)));
            }
            return new RequestsResult(node.path("ok").asBoolean(false), node.path("message").asText(""), list);
        } catch (Exception e) {
            return new RequestsResult(false, "Le service de credit est momentanement indisponible.", List.of());
        }
    }

    private Result call(String tool, Map<String, Object> arguments) {
        try {
            JsonNode node = json.readTree(callText(tool, arguments));
            return new Result(node.path("ok").asBoolean(false), node.path("message").asText(""),
                    node.path("data").isNull() ? null : node.path("data").asText(null));
        } catch (Exception e) {
            return new Result(false, "Le service de credit est momentanement indisponible.", null);
        }
    }

    /** Appelle l'outil et renvoie le texte JSON de sa reponse (exception si le serveur signale une erreur). */
    private String callText(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = client().callTool(new McpSchema.CallToolRequest(tool, arguments));
        if (Boolean.TRUE.equals(result.isError())) {
            throw new IllegalStateException("Le service de credit a refuse la requete.");
        }
        return result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(c -> ((McpSchema.TextContent) c).text())
                .findFirst().orElseThrow(() -> new IllegalStateException("Reponse vide"));
    }

    /** Le client MCP qui expose les outils de credit (retrouve une fois puis memorise). */
    private McpSyncClient client() {
        McpSyncClient c = creditClient;
        if (c == null) {
            c = clients.stream()
                    .filter(cl -> cl.listTools().tools().stream().anyMatch(t -> t.name().equals("prepareCreditRequest")))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Serveur MCP de credit introuvable"));
            creditClient = c;
        }
        return c;
    }
}
