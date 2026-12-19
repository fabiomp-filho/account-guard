package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class LoginEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoginEventPublisher.class);

    private final KafkaTemplate<String, LoginSucceededEvent> kafkaTemplate;
    private final String topic;

    public LoginEventPublisher(KafkaTemplate<String, LoginSucceededEvent> kafkaTemplate,
                               @Value("${account-guard.kafka.login-succeeded-topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * Fire-and-forget: a broker outage must not block users from logging in.
     * The user id is the record key, so events of one user keep their order.
     */
    public void publish(LoginSucceededEvent event) {
        kafkaTemplate.send(topic, event.userId().toString(), event)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("Failed to publish login event {} for user {}", event.eventId(), event.userId(), error);
                    }
                });
    }
}
