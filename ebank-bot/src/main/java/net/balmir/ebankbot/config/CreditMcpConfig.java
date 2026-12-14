package net.balmir.ebankbot.config;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.util.Set;

@Configuration
public class CreditMcpConfig {

    /** Outils de credit: appeles par le code du bot avec le chatId Telegram, jamais par le modele de langage. */
    static final Set<String> CREDIT_TOOLS = Set.of(
            "linkTelegramAccount", "prepareCreditRequest", "confirmCreditRequest", "cancelCreditRequest",
            "myCreditRequests");

    /**
     * Retire les outils de credit de ceux proposes au modele: sinon une conversation pourrait lui faire
     * appeler un outil avec le chatId d'un autre client. Le depot passe uniquement par le dialogue du bot.
     */
    @Bean
    McpToolFilter creditToolsHiddenFromModel() {
        return (connection, tool) -> !CREDIT_TOOLS.contains(tool.name());
    }

    /**
     * Ajoute la cle de service, et seulement pour le serveur MCP de credit (les autres serveurs MCP
     * ne la recoivent jamais).
     */
    @Bean
    McpSyncHttpClientRequestCustomizer creditServiceKey(
            @Value("${spring.ai.mcp.client.streamable-http.connections.credit.url}") String creditUrl,
            @Value("${ebank.credit.service-key:}") String serviceKey) {
        URI credit = URI.create(creditUrl);
        return (builder, method, endpoint, body, context) -> {
            boolean sameServer = endpoint.getHost().equals(credit.getHost()) && endpoint.getPort() == credit.getPort();
            if (sameServer && !serviceKey.isBlank()) {
                builder.header("X-Service-Key", serviceKey);
            }
        };
    }
}
