package com.fabiomartins.accountguard.auth.api;

import com.fabiomartins.accountguard.auth.TestcontainersConfiguration;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaConnectionDetails;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
@Import(TestcontainersConfiguration.class)
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "s3cret-password";
    /** Matches account-guard.login-protection in application.yml. */
    private static final int FREE_ATTEMPTS = 3;
    private static final Duration MIN_DELAY_AFTER_FREE_ATTEMPTS = Duration.ofMillis(250);
    private static final String TRACEPARENT_HEADER = "traceparent";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Value("${account-guard.kafka.login-succeeded-topic}")
    private String loginTopic;

    @Test
    void registerLoginAccessProtectedResourceAndRefresh() throws Exception {
        String email = uniqueEmail();
        register(email);

        JsonNode tokens = login(email, PASSWORD);
        String accessToken = tokens.get("accessToken").asText();

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        String refreshToken = tokens.get("refreshToken").asText();
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk());

        // refresh tokens are single-use
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void successfulLoginPublishesEventWithTraceContext() throws Exception {
        String email = uniqueEmail();
        register(email);
        login(email, PASSWORD);

        try (KafkaConsumer<String, String> consumer = newConsumer()) {
            consumer.subscribe(List.of(loginTopic));
            ConsumerRecord<String, String> event = pollForEmail(consumer, email);
            assertThat(objectMapper.readTree(event.value()).get("deviceId").asText()).isEqualTo("device-1");
            assertThat(event.headers().lastHeader(TRACEPARENT_HEADER))
                    .as("trace context propagated to consumers")
                    .isNotNull();
        }
    }

    @Test
    void repeatedFailuresNeverLockOutTheOwner() throws Exception {
        String email = uniqueEmail();
        register(email);

        for (int attempt = 0; attempt < 6; attempt++) {
            mockMvc.perform(loginRequest(email, "wrong-password"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist(HttpHeaders.RETRY_AFTER));
        }

        login(email, PASSWORD);
    }

    @Test
    void repeatedFailuresAreSlowedDownWithoutChangingTheAnswer() throws Exception {
        String email = uniqueEmail();
        register(email);
        for (int attempt = 0; attempt < FREE_ATTEMPTS; attempt++) {
            mockMvc.perform(loginRequest(email, "wrong-password")).andExpect(status().isUnauthorized());
        }

        long start = System.nanoTime();
        mockMvc.perform(loginRequest(email, "wrong-password")).andExpect(status().isUnauthorized());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(elapsed).isGreaterThanOrEqualTo(MIN_DELAY_AFTER_FREE_ATTEMPTS);
    }

    @Test
    void unknownEmailAndWrongPasswordGetTheSameAnswer() throws Exception {
        String email = uniqueEmail();
        register(email);

        String wrongPassword = mockMvc.perform(loginRequest(email, "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = mockMvc.perform(loginRequest(uniqueEmail(), "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void registeringATakenEmailLooksTheSameAndKeepsTheOriginalPassword() throws Exception {
        String email = uniqueEmail();
        register(email);

        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "another-password", "displayName", "Mallory"))))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        login(email, PASSWORD);
    }

    @Test
    void jwksExposesPublicKey() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD, "displayName", "Jane"))))
                .andExpect(status().isAccepted());
    }

    private JsonNode login(String email, String password) throws Exception {
        String body = mockMvc.perform(loginRequest(email, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private RequestBuilder loginRequest(String email, String password) throws Exception {
        return post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password, "deviceId", "device-1")));
    }

    private KafkaConsumer<String, String> newConsumer() {
        return new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, String.join(",", kafkaConnectionDetails.getBootstrapServers()),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
    }

    private static ConsumerRecord<String, String> pollForEmail(KafkaConsumer<String, String> consumer, String email) {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> record : records) {
                if (record.value().contains(email)) {
                    return record;
                }
            }
        }
        throw new AssertionError("No login event found for " + email);
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
