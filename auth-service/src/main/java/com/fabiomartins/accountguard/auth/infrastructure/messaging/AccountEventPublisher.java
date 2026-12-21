package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Publishes account events without waiting for the broker. For reset requests this is
 * also a privacy measure: waiting only when the email exists would make that request
 * measurably slower and reveal which emails have an account.
 */
@Component
public class AccountEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AccountEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String passwordChangedTopic;
    private final String sessionsRevokedTopic;
    private final String passwordResetRequestedTopic;

    public AccountEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                 @Value("${account-guard.kafka.password-changed-topic}") String passwordChangedTopic,
                                 @Value("${account-guard.kafka.sessions-revoked-topic}") String sessionsRevokedTopic,
                                 @Value("${account-guard.kafka.password-reset-requested-topic}") String passwordResetRequestedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.passwordChangedTopic = passwordChangedTopic;
        this.sessionsRevokedTopic = sessionsRevokedTopic;
        this.passwordResetRequestedTopic = passwordResetRequestedTopic;
    }

    public void passwordChanged(PasswordChangedEvent event) {
        send(passwordChangedTopic, event.userId().toString(), event, event.eventId());
    }

    public void sessionsRevoked(SessionsRevokedEvent event) {
        send(sessionsRevokedTopic, event.userId().toString(), event, event.eventId());
    }

    public void passwordResetRequested(PasswordResetRequestedEvent event) {
        send(passwordResetRequestedTopic, event.email(), event, event.eventId());
    }

    private void send(String topic, String key, Object event, UUID eventId) {
        kafkaTemplate.send(topic, key, event).whenComplete((result, error) -> {
            if (error != null) {
                log.error("Failed to publish event {} to {}", eventId, topic, error);
            }
        });
    }
}
