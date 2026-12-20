package com.fabiomartins.accountguard.device.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class DeviceApiIntegrationTest {

    private static final int REDIS_PORT = 6379;
    private static final String OFFICE_IP = "201.17.88.140";
    private static final String SAME_OFFICE_IP = "201.17.88.7";
    private static final String OTHER_NETWORK_IP = "187.45.112.9";

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(REDIS_PORT);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void cookieTokenKeepsTheSameDeviceId() throws Exception {
        Map<String, String> signals = browserSignals();
        JsonNode first = identify(null, OFFICE_IP, signals);

        JsonNode again = identify(first.get("token").asText(), OTHER_NETWORK_IP, Map.of());

        assertThat(again.get("deviceId")).isEqualTo(first.get("deviceId"));
    }

    @Test
    void lostCookieIsReidentifiedOnTheSameNetworkOnly() throws Exception {
        Map<String, String> signals = browserSignals();
        JsonNode original = identify(null, OFFICE_IP, signals);

        Map<String, String> updatedBrowser = new HashMap<>(signals);
        updatedBrowser.put("userAgent", "Mozilla/5.0 Chrome/132.0");
        JsonNode sameNetwork = identify(null, SAME_OFFICE_IP, updatedBrowser);
        JsonNode otherNetwork = identify(null, OTHER_NETWORK_IP, signals);

        assertThat(sameNetwork.get("deviceId")).isEqualTo(original.get("deviceId"));
        assertThat(otherNetwork.get("deviceId")).isNotEqualTo(original.get("deviceId"));
    }

    @Test
    void similarMachineOnTheSameNetworkIsNotMerged() throws Exception {
        Map<String, String> signals = browserSignals();
        JsonNode colleague = identify(null, OFFICE_IP, signals);

        Map<String, String> sameModelOtherMachine = new HashMap<>(signals);
        sameModelOtherMachine.put("canvas", UUID.randomUUID().toString());
        JsonNode other = identify(null, SAME_OFFICE_IP, sameModelOtherMachine);

        assertThat(other.get("deviceId")).isNotEqualTo(colleague.get("deviceId"));
    }

    @Test
    void forgedTokenGetsANewDevice() throws Exception {
        String forged = UUID.randomUUID() + ".1766248800.k1.forged-signature";

        JsonNode result = identify(forged, OTHER_NETWORK_IP, Map.of());

        assertThat(result.get("deviceId").asText()).isNotEqualTo(forged.substring(0, 36));
    }

    @Test
    void manyAccountsFromOneDeviceRaiseTheChallenge() throws Exception {
        String deviceId = identify(null, OTHER_NETWORK_IP, Map.of()).get("deviceId").asText();

        String challenge = "NONE";
        for (int account = 0; account < 8; account++) {
            String email = "victim-" + account + "@example.com";
            challenge = assess(deviceId, email);
            recordFailure(deviceId, email);
        }

        assertThat(challenge).isEqualTo("STEP_UP");
    }

    private JsonNode identify(String token, String ipAddress, Map<String, String> signals) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("token", token);
        body.put("ipAddress", ipAddress);
        body.put("signals", signals);
        return postJson("/internal/v1/devices/identify", body);
    }

    private String assess(String deviceId, String email) throws Exception {
        return postJson("/internal/v1/login-assessments",
                Map.of("deviceId", deviceId, "ipAddress", OTHER_NETWORK_IP, "email", email))
                .get("challenge").asText();
    }

    private void recordFailure(String deviceId, String email) throws Exception {
        mockMvc.perform(post("/internal/v1/login-outcomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deviceId", deviceId, "ipAddress", OTHER_NETWORK_IP, "email", email, "success", false))))
                .andExpect(status().isNoContent());
    }

    private JsonNode postJson(String path, Object body) throws Exception {
        String response = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private static Map<String, String> browserSignals() {
        return Map.of(
                "userAgent", "Mozilla/5.0 Chrome/131.0",
                "language", "pt-BR",
                "timezone", "America/Fortaleza",
                "screen", "1920x1080x24",
                "platform", "Win32",
                "canvas", UUID.randomUUID().toString());
    }
}
