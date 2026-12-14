package net.balmir.ebankbot.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
public class EbankAIAgent {
    /**
     * Les donnees bancaires viennent des outils MCP (clients, comptes): le modele doit les appeler
     * au lieu de repondre "je ne sais pas" faute de contexte. Les demandes de credit ne passent
     * pas par le modele (dialogue deterministe avec confirmation explicite).
     */
    static final String SYSTEM_PROMPT = """
            Vous etes un assistant bancaire qui repond en francais aux questions de l'utilisateur
            sur les clients et les comptes bancaires.
            Pour toute question sur des clients, des comptes ou des soldes, appelez d'abord les outils
            disponibles et appuyez-vous uniquement sur leurs resultats.
            Si les outils ne renvoient rien ou ne permettent pas de repondre, dites-le simplement
            (par exemple: "Je n'ai trouve aucune information correspondante") sans inventer de donnees.
            Pour une demande de credit, invitez l'utilisateur a utiliser la commande /credit sur Telegram
            ou le formulaire de l'application: vous ne creez jamais de demande vous-meme.
            """;

    private ChatClient chatClient;

    public EbankAIAgent(ChatClient.Builder chatClient,
                        ChatMemory chatMemory, ToolCallbackProvider tools) {
        this.chatClient = chatClient
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultToolCallbacks(tools)
                .build();
    }
    public String chat(Prompt prompt){
        return chatClient.prompt(prompt).call().content();
    }
    public Flux<String> chatStream(Prompt prompt){
        return chatClient.prompt(prompt).stream().content();
    }
}