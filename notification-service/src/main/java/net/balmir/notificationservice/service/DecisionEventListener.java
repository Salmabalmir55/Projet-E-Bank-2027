package net.balmir.notificationservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.balmir.notificationservice.dto.DecisionEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Consomme les decisions de credit publiees par credit-service. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ebank.events.enabled", havingValue = "true", matchIfMissing = true)
class DecisionEventListener {

    private final NotificationService service;
    private final JsonMapper json;

    @KafkaListener(topics = "${ebank.events.topic.decided:credit.request.decided}")
    void onDecision(String payload) {
        DecisionEvent event;
        try {
            event = json.readValue(payload, DecisionEvent.class);
            service.handleDecision(event);
        } catch (IllegalArgumentException | tools.jackson.core.JacksonException invalid) {
            // Message illisible ou incomplet: inutile de le rejouer indefiniment, on le journalise et on passe.
            log.error("Message ignore (invalide): {}", payload, invalid);
        }
        // Toute autre erreur (base indisponible...) remonte: Kafka rejouera le message.
    }
}
