package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.stereotype.Component;

/**
 * Uses its own JSON producer instead of declaring a {@link KafkaTemplate} bean, which would
 * replace the one Spring Boot configures for the rest of the service.
 */
@Component
public class LoginFlaggedPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoginFlaggedPublisher.class);

    private final KafkaTemplate<String, LoginFlaggedEvent> kafkaTemplate;
    private final String topic;

    public LoginFlaggedPublisher(ProducerFactory<?, ?> producerFactory,
                                 @Value("${account-guard.kafka.login-flagged-topic}") String topic) {
        JsonSerializer<LoginFlaggedEvent> valueSerializer = new JsonSerializer<>();
        valueSerializer.setAddTypeInfo(false);
        this.kafkaTemplate = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                producerFactory.getConfigurationProperties(), new StringSerializer(), valueSerializer));
        this.kafkaTemplate.setObservationEnabled(true);
        this.topic = topic;
    }

    public void publish(LoginFlaggedEvent event) {
        kafkaTemplate.send(topic, event.userId().toString(), event)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("Failed to publish flagged login {} for user {}", event.eventId(), event.userId(), error);
                    }
                });
    }
}
