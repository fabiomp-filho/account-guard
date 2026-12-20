package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import com.fabiomartins.accountguard.risk.TestcontainersConfiguration;
import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import com.fabiomartins.accountguard.risk.domain.RiskLevel;
import com.fabiomartins.accountguard.risk.domain.RiskReason;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.KnownDeviceRepository;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.LoginAssessmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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

    @Value("${account-guard.kafka.login-flagged-topic}")
    private String flaggedTopic;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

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
        assertThat(flaggedEventFor(userId)).contains("NEW_DEVICE").contains("jane@example.com");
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

    private String flaggedEventFor(UUID userId) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, String.join(",", kafkaConnectionDetails.getBootstrapServers()),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(flaggedTopic));
            return await().atMost(TIMEOUT).until(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (userId.toString().equals(record.key())) {
                        return record.value();
                    }
                }
                return null;
            }, value -> value != null);
        }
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
