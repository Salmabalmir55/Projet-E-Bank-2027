package net.balmir.creditservice.events;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publie les evenements sur Kafka UNIQUEMENT apres la validation (commit) de la
 * transaction: un evenement n'est jamais emis pour une demande absente de la base.
 * Cle du message = reference de la demande, ce qui garantit l'ordre des evenements
 * d'une meme demande (meme partition).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ebank.events.enabled", havingValue = "true", matchIfMissing = true)
class CreditEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String createdTopic;
    private final String decidedTopic;

    CreditEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json,
                         @Value("${ebank.events.topic.created:credit.request.created}") String createdTopic,
                         @Value("${ebank.events.topic.decided:credit.request.decided}") String decidedTopic) {
        this.kafka = kafka;
        this.json = json;
        this.createdTopic = createdTopic;
        this.decidedTopic = decidedTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(CreditEvent event) {
        String topic = event.type() == CreditEvent.EventType.CREDIT_REQUEST_CREATED ? createdTopic : decidedTopic;
        try {
            kafka.send(topic, event.reference(), json.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.error("Echec de publication de l'evenement {} ({}) sur {}", event.eventId(), event.reference(), topic, error);
                        } else {
                            log.info("Evenement {} publie sur {} (cle={})", event.type(), topic, event.reference());
                        }
                    });
        } catch (RuntimeException e) {
            // La demande est deja enregistree: on journalise sans faire echouer l'appel du client.
            log.error("Echec de publication de l'evenement {} ({})", event.eventId(), event.reference(), e);
        }
    }
}
