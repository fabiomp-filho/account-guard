package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import com.fabiomartins.accountguard.risk.TestcontainersConfiguration;
import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import com.fabiomartins.accountguard.risk.domain.RiskLevel;
import com.fabiomartins.accountguard.risk.domain.RiskReason;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.KnownDeviceRepository;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.LoginAssessmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LoginEventListenerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final String IP = "203.0.113.10";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LoginAssessmentRepository assessmentRepository;

    @Autowired
    private KnownDeviceRepository deviceRepository;

    @Value("${account-guard.kafka.login-succeeded-topic}")
    private String topic;

    @Test
    void secondDeviceIsFlaggedAsHighRisk() throws Exception {
        UUID userId = UUID.randomUUID();

        publish(event(userId, "phone"));
        awaitAssessments(userId, 1);

        publish(event(userId, "laptop"));
        List<LoginAssessment> assessments = awaitAssessments(userId, 2);

        LoginAssessment latest = assessments.getFirst();
        assertThat(latest.getDeviceId()).isEqualTo("laptop");
        assertThat(latest.getRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(latest.getReasons()).containsExactly(RiskReason.NEW_DEVICE);
        assertThat(deviceRepository.findByUserIdOrderByLastSeenAtDesc(userId)).hasSize(2);
    }

    @Test
    void redeliveredEventIsProcessedOnce() throws Exception {
        UUID userId = UUID.randomUUID();
        LoginSucceededEvent event = event(userId, "phone");

        publish(event);
        publish(event);
        publish(event(userId, "phone"));

        awaitAssessments(userId, 2);
        assertThat(assessmentRepository.findByUserIdOrderByOccurredAtDesc(userId, Pageable.unpaged()))
                .extracting(LoginAssessment::getEventId)
                .doesNotHaveDuplicates();
    }

    private void publish(LoginSucceededEvent event) throws Exception {
        kafkaTemplate.send(topic, event.userId().toString(), objectMapper.writeValueAsString(event)).get();
    }

    private List<LoginAssessment> awaitAssessments(UUID userId, int expected) {
        return await().atMost(TIMEOUT).until(
                () -> assessmentRepository.findByUserIdOrderByOccurredAtDesc(userId, Pageable.unpaged()),
                assessments -> assessments.size() == expected);
    }

    private static LoginSucceededEvent event(UUID userId, String deviceId) {
        return new LoginSucceededEvent(UUID.randomUUID(), userId, "jane@example.com", deviceId, IP, "JUnit",
                Instant.now());
    }
}
