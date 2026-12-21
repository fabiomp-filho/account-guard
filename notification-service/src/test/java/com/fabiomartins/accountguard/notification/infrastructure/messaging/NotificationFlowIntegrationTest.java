package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Testcontainers
class NotificationFlowIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Container
    @ServiceConnection
    static final KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.1"));

    @MockitoBean
    private JavaMailSender mailSender;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Value("${account-guard.kafka.verification-code-topic}")
    private String verificationCodeTopic;

    @Value("${account-guard.kafka.login-flagged-topic}")
    private String loginFlaggedTopic;

    @Value("${account-guard.kafka.password-reset-requested-topic}")
    private String passwordResetRequestedTopic;

    @Test
    void verificationCodeEventBecomesAnEmail() {
        kafkaTemplate.send(verificationCodeTopic, "jane@example.com", """
                {"eventId":"8c1f6c8e-2f4b-4a51-9d1e-1b2c3d4e5f60","email":"jane@example.com","displayName":"Jane",
                 "code":"482913","expiresAt":"2026-12-20T18:10:00Z"}
                """);

        SimpleMailMessage sent = awaitEmailTo("jane@example.com");
        assertThat(sent.getText()).contains("482913");
    }

    @Test
    void flaggedLoginEventBecomesAnAlert() {
        kafkaTemplate.send(loginFlaggedTopic, "user", """
                {"eventId":"0b9e7a3c-6d2f-4e1a-8c5b-7a6f5e4d3c2b","userId":"6c1b8f8e-3c4e-4c2b-9b0e-5f6d7e8f9a0b",
                 "email":"bob@example.com","deviceId":"laptop","ipAddress":"187.45.112.9","userAgent":"Firefox",
                 "occurredAt":"2026-12-20T18:00:00Z","reasons":["NEW_DEVICE"]}
                """);

        SimpleMailMessage sent = awaitEmailTo("bob@example.com");
        assertThat(sent.getSubject()).isEqualTo("New sign-in to your account");
    }

    @Test
    void passwordResetEventBecomesAnEmailWithTheLink() {
        kafkaTemplate.send(passwordResetRequestedTopic, "carol@example.com", """
                {"eventId":"1d2c3b4a-5f6e-4d7c-9b8a-a1b2c3d4e5f6","email":"carol@example.com","displayName":"Carol",
                 "resetToken":"reset-token-123","expiresAt":"2026-12-20T18:30:00Z"}
                """);

        SimpleMailMessage sent = awaitEmailTo("carol@example.com");
        assertThat(sent.getText()).contains("/reset-password?token=reset-token-123");
    }

    private SimpleMailMessage awaitEmailTo(String recipient) {
        return await().atMost(TIMEOUT).until(() -> {
            ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
            try {
                verify(mailSender, atLeastOnce()).send(message.capture());
            } catch (AssertionError notYet) {
                return null;
            }
            return message.getAllValues().stream()
                    .filter(sent -> sent.getTo() != null && sent.getTo()[0].equals(recipient))
                    .findFirst()
                    .orElse(null);
        }, sent -> sent != null);
    }
}
