package com.fabiomartins.accountguard.bff.infrastructure.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class VerificationCodePublisher {

    private static final long SEND_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, VerificationCodeRequestedEvent> kafkaTemplate;
    private final String topic;

    public VerificationCodePublisher(KafkaTemplate<String, VerificationCodeRequestedEvent> kafkaTemplate,
                                     @Value("${account-guard.kafka.verification-code-topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * Waits for the broker: the person is about to be asked for this code, so a lost
     * message must surface as an error instead of a code that never arrives.
     */
    public void publish(VerificationCodeRequestedEvent event) {
        try {
            kafkaTemplate.send(topic, event.email(), event).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending the verification code", interrupted);
        } catch (ExecutionException | TimeoutException failed) {
            throw new IllegalStateException("Verification code could not be sent", failed);
        }
    }
}
