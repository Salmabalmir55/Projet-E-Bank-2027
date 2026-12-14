package net.balmir.creditservice.events;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.apache.kafka.clients.admin.NewTopic;

/** Cree les topics au demarrage s'ils n'existent pas (3 partitions, cle = reference). */
@Configuration
@ConditionalOnProperty(name = "ebank.events.enabled", havingValue = "true", matchIfMissing = true)
class KafkaTopicsConfig {

    @Bean
    NewTopic creditCreatedTopic(@Value("${ebank.events.topic.created:credit.request.created}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic creditDecidedTopic(@Value("${ebank.events.topic.decided:credit.request.decided}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
