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
import org.springframework.test.web.servlet.ResultActions;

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
    private static final String NEW_PASSWORD = "brand-new-passphrase";
    private static final String BEARER = "Bearer ";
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

    @Value("${account-guard.kafka.password-reset-requested-topic}")
    private String resetTopic;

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
    void changingThePasswordEndsEverySignIn() throws Exception {
        String email = uniqueEmail();
        register(email);
        JsonNode laptop = login(email, PASSWORD);
        JsonNode phone = login(email, PASSWORD);

        mockMvc.perform(post("/api/v1/account/password")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + laptop.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))))
                .andExpect(status().isNoContent());

        assertRefreshRejected(laptop);
        assertRefreshRejected(phone);
        mockMvc.perform(loginRequest(email, PASSWORD)).andExpect(status().isUnauthorized());
        login(email, NEW_PASSWORD);
    }

    @Test
    void wrongCurrentPasswordIsRejected() throws Exception {
        String email = uniqueEmail();
        register(email);
        JsonNode tokens = login(email, PASSWORD);

        mockMvc.perform(post("/api/v1/account/password")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokens.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "not-my-password", "newPassword", NEW_PASSWORD))))
                .andExpect(status().isBadRequest());

        login(email, PASSWORD);
    }

    @Test
    void signOutEverywhereRevokesEveryRefreshToken() throws Exception {
        String email = uniqueEmail();
        register(email);
        JsonNode laptop = login(email, PASSWORD);
        JsonNode phone = login(email, PASSWORD);

        mockMvc.perform(post("/api/v1/account/sign-out-everywhere")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + laptop.get("accessToken").asText()))
                .andExpect(status().isNoContent());

        assertRefreshRejected(laptop);
        assertRefreshRejected(phone);
    }

    @Test
    void passwordResetLinkWorksOnceAndEndsOldSignIns() throws Exception {
        String email = uniqueEmail();
        register(email);
        JsonNode before = login(email, PASSWORD);

        mockMvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email))))
                .andExpect(status().isAccepted());
        String resetToken = objectMapper.readTree(awaitEvent(resetTopic, email).value()).get("resetToken").asText();

        confirmReset(resetToken).andExpect(status().isNoContent());
        confirmReset(resetToken).andExpect(status().isBadRequest());

        assertRefreshRejected(before);
        login(email, NEW_PASSWORD);
    }

    @Test
    void resetRequestLooksTheSameForUnknownEmails() throws Exception {
        String known = uniqueEmail();
        register(known);

        String knownAnswer = mockMvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", known))))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String unknownAnswer = mockMvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", uniqueEmail()))))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownAnswer).isEqualTo(knownAnswer).isEmpty();
    }

    @Test
    void jwksExposesPublicKey() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    private ResultActions confirmReset(String resetToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/password-resets/confirm").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", resetToken, "newPassword", NEW_PASSWORD))));
    }

    private void assertRefreshRejected(JsonNode tokens) throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", tokens.get("refreshToken").asText()))))
                .andExpect(status().isUnauthorized());
    }

    private ConsumerRecord<String, String> awaitEvent(String topic, String key) {
        try (KafkaConsumer<String, String> consumer = newConsumer()) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (System.nanoTime() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (key.equals(record.key())) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("No event on " + topic + " for " + key);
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
