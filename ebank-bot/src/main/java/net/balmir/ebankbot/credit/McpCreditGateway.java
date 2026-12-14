package net.balmir.ebankbot.credit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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

    private Result call(String tool, Map<String, Object> arguments) {
        try {
            McpSchema.CallToolResult result = client().callTool(new McpSchema.CallToolRequest(tool, arguments));
            String text = result.content().stream()
                    .filter(McpSchema.TextContent.class::isInstance)
                    .map(c -> ((McpSchema.TextContent) c).text())
                    .findFirst().orElse("");
            if (Boolean.TRUE.equals(result.isError())) {
                return new Result(false, "Le service de credit a refuse la requete.", null);
            }
            JsonNode node = json.readTree(text);
            return new Result(node.path("ok").asBoolean(false), node.path("message").asText(""),
                    node.path("data").isNull() ? null : node.path("data").asText(null));
        } catch (Exception e) {
            return new Result(false, "Le service de credit est momentanement indisponible.", null);
        }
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
