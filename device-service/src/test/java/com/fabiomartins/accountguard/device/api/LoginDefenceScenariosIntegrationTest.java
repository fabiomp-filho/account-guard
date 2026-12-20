package com.fabiomartins.accountguard.device.api;

import com.fabiomartins.accountguard.device.infrastructure.token.DeviceTokenProperties;
import com.fabiomartins.accountguard.device.infrastructure.token.DeviceTokenSigner;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login defences exercised against a real Redis through the internal API, as the BFF
 * calls it, with test users:
 *
 * <ul>
 *   <li>Alice: regular user on her office laptop.</li>
 *   <li>Bob: Alice's colleague, same office network, same laptop model.</li>
 *   <li>Carol: target of a distributed attack from many fresh devices and addresses.</li>
 *   <li>Mallory: attacker trying many accounts from one machine, or forging tokens.</li>
 * </ul>
 *
 * Expected challenges are chosen well away from the jittered thresholds, so the
 * scenarios are deterministic.
 */
@SpringBootTest(properties = {
        "account-guard.device-token.keys.k0=previous-key-still-accepted",
        "account-guard.device-token.current-key=k1"})
@AutoConfigureMockMvc
@Testcontainers
class LoginDefenceScenariosIntegrationTest {

    private static final int REDIS_PORT = 6379;
    private static final String OFFICE_IP = "201.17.88.140";
    private static final String OFFICE_IP_OTHER_DESK = "201.17.88.7";
    private static final String HOME_IP = "177.92.14.33";
    private static final String MALLORY_IP = "185.220.101.4";
    private static final String CAROL = "carol@example.com";

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(REDIS_PORT);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void aliceKeepsTheSameDeviceWhereverSheConnectsFrom() throws Exception {
        JsonNode office = identify(null, OFFICE_IP, officeLaptop());

        JsonNode home = identify(office.get("token").asText(), HOME_IP, officeLaptop());

        assertThat(home.get("deviceId")).isEqualTo(office.get("deviceId"));
        assertThat(assess(home.get("deviceId").asText(), HOME_IP, "alice@example.com")).isEqualTo("NONE");
    }

    @Test
    void aliceClearsHerCookiesAndIsRecognisedAfterABrowserUpdate() throws Exception {
        Map<String, String> laptop = officeLaptop();
        JsonNode before = identify(null, OFFICE_IP, laptop);

        Map<String, String> updated = new HashMap<>(laptop);
        updated.put("userAgent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/132.0");
        JsonNode after = identify(null, OFFICE_IP_OTHER_DESK, updated);

        assertThat(after.get("deviceId")).isEqualTo(before.get("deviceId"));
        JsonNode withNewCookie = identify(after.get("token").asText(), HOME_IP, Map.of());
        assertThat(withNewCookie.get("deviceId")).as("the reissued cookie keeps the device").isEqualTo(before.get("deviceId"));
    }

    @Test
    void bobOnTheSameLaptopModelIsNotMistakenForAlice() throws Exception {
        Map<String, String> aliceLaptop = officeLaptop();
        JsonNode alice = identify(null, OFFICE_IP, aliceLaptop);

        Map<String, String> bobLaptop = new HashMap<>(aliceLaptop);
        bobLaptop.put("canvas", UUID.randomUUID().toString());
        JsonNode bob = identify(null, OFFICE_IP_OTHER_DESK, bobLaptop);

        assertThat(bob.get("deviceId")).isNotEqualTo(alice.get("deviceId"));
    }

    @Test
    void aliceOutsideTheOfficeWithoutCookieGetsANewDevice() throws Exception {
        Map<String, String> laptop = officeLaptop();
        JsonNode office = identify(null, OFFICE_IP, laptop);

        JsonNode elsewhere = identify(null, HOME_IP, laptop);

        assertThat(elsewhere.get("deviceId")).isNotEqualTo(office.get("deviceId"));
    }

    @Test
    void malloryTryingManyAccountsFromOneMachineEndsInStepUp() throws Exception {
        String device = identify(null, MALLORY_IP, Map.of()).get("deviceId").asText();

        String challenge = "NONE";
        for (int account = 0; account < 8; account++) {
            String victim = "victim-" + account + "@example.com";
            challenge = assess(device, MALLORY_IP, victim);
            recordFailure(device, MALLORY_IP, victim);
        }

        assertThat(challenge).isEqualTo("STEP_UP");
    }

    @Test
    void attackSpreadOverManyDevicesStillProtectsCarol() throws Exception {
        for (int attacker = 0; attacker < 10; attacker++) {
            String ip = "45.83.%d.%d".formatted(attacker, attacker + 10);
            String device = identify(null, ip, Map.of()).get("deviceId").asText();
            assess(device, ip, CAROL);
            recordFailure(device, ip, CAROL);
        }

        String freshDevice = identify(null, HOME_IP, Map.of()).get("deviceId").asText();

        assertThat(assess(freshDevice, HOME_IP, CAROL)).isEqualTo("CAPTCHA");
    }

    @Test
    void malloryCannotForgeOrReuseAnotherDeviceId() throws Exception {
        String aliceDevice = identify(null, OFFICE_IP, officeLaptop()).get("deviceId").asText();
        String forged = aliceDevice + ".1766248800.k1.made-up-signature";

        JsonNode result = identify(forged, MALLORY_IP, Map.of());

        assertThat(result.get("deviceId").asText()).isNotEqualTo(aliceDevice);
    }

    @Test
    void cookiesSignedWithThePreviousKeyKeepTheirDeviceAndAreResigned() throws Exception {
        UUID deviceId = UUID.randomUUID();
        String oldToken = new DeviceTokenSigner(new DeviceTokenProperties(
                Map.of("k0", "previous-key-still-accepted"), "k0", Duration.ofDays(7)))
                .issue(deviceId, Instant.now());

        JsonNode result = identify(oldToken, HOME_IP, Map.of());

        assertThat(result.get("deviceId").asText()).isEqualTo(deviceId.toString());
        assertThat(result.get("token").asText()).contains(".k1.");
    }

    @Test
    void reputationCountersNeverStoreEmailAddresses() throws Exception {
        String device = identify(null, MALLORY_IP, Map.of()).get("deviceId").asText();
        assess(device, MALLORY_IP, CAROL);
        recordFailure(device, MALLORY_IP, CAROL);

        for (String key : redisTemplate.keys("rep:*")) {
            assertThat(key).doesNotContain(CAROL);
            if ("set".equals(redisTemplate.type(key).code())) {
                assertThat(redisTemplate.opsForSet().members(key)).noneMatch(member -> member.contains(CAROL));
            }
        }
    }

    private JsonNode identify(String token, String ipAddress, Map<String, String> signals) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("token", token);
        body.put("ipAddress", ipAddress);
        body.put("signals", signals);
        return postJson("/internal/v1/devices/identify", body);
    }

    private String assess(String deviceId, String ipAddress, String email) throws Exception {
        return postJson("/internal/v1/login-assessments",
                Map.of("deviceId", deviceId, "ipAddress", ipAddress, "email", email))
                .get("challenge").asText();
    }

    private void recordFailure(String deviceId, String ipAddress, String email) throws Exception {
        mockMvc.perform(post("/internal/v1/login-outcomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deviceId", deviceId, "ipAddress", ipAddress, "email", email, "success", false))))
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

    /** A Windows laptop; the canvas hash is unique per physical machine. */
    private static Map<String, String> officeLaptop() {
        return Map.of(
                "userAgent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0",
                "language", "pt-BR",
                "timezone", "America/Fortaleza",
                "screen", "1920x1080x24",
                "platform", "Win32",
                "hardwareConcurrency", "8",
                "canvas", UUID.randomUUID().toString());
    }
}
