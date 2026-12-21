package com.fabiomartins.accountguard.bff;

import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodePublisher;
import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodeRequestedEvent;
import com.fabiomartins.accountguard.bff.infrastructure.session.UserSessionTerminator;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/**
 * Sign-in flows over real HTTP, with Spring Session stored in a real Redis: proves that
 * everything kept in the session (tokens, security context, a pending step-up sign-in)
 * survives serialization, and that the cookies have the intended attributes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.kafka.admin.auto-create=false", "spring.kafka.listener.auto-startup=false"})
@Testcontainers
class RedisSessionIntegrationTest {

    private static final int REDIS_PORT = 6379;
    private static final String SESSION_COOKIE = "ACCOUNT_GUARD_SESSION";
    private static final String DEVICE_COOKIE = "agd";
    private static final String SESSION_KEYS = "account-guard:bff:session:sessions:*";
    private static final String DEVICE_ID = "7d4c2a10-8f3e-4b6a-9c1d-2e5f6a7b8c9d";
    private static final String DEVICE_TOKEN = DEVICE_ID + ".1766248800.k1.signature";
    private static final String ALICE_LOGIN = "{\"email\":\"alice@example.com\",\"password\":\"correct-horse-battery\"}";
    private static final UUID ALICE_ID = UUID.fromString("6c1b8f8e-3c4e-4c2b-9b0e-5f6d7e8f9a0b");
    private static final String BOB_LOGIN = "{\"email\":\"bob@example.com\",\"password\":\"correct-horse-battery\"}";
    private static final String BOB_PROFILE =
            "{\"id\":\"9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d\",\"email\":\"bob@example.com\",\"displayName\":\"Bob\",\"createdAt\":\"2026-01-01T10:00:00Z\"}";
    private static final String ALICE_PROFILE =
            "{\"id\":\"6c1b8f8e-3c4e-4c2b-9b0e-5f6d7e8f9a0b\",\"email\":\"alice@example.com\",\"displayName\":\"Alice\",\"createdAt\":\"2026-01-01T10:00:00Z\"}";

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(REDIS_PORT);

    private static final MockWebServer backend = new MockWebServer();
    private static final AtomicReference<String> challenge = new AtomicReference<>("NONE");

    @LocalServerPort
    private int port;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private UserSessionTerminator sessionTerminator;

    @Autowired
    private SessionRepository<? extends Session> sessionRepository;

    @MockitoBean
    private VerificationCodePublisher verificationCodePublisher;

    @BeforeAll
    static void startBackend() throws IOException {
        backend.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                String path = request.getPath() == null ? "" : request.getPath();
                if (path.startsWith("/internal/v1/devices/identify")) {
                    return json("{\"deviceId\":\"" + DEVICE_ID + "\",\"token\":\"" + DEVICE_TOKEN + "\"}");
                }
                if (path.startsWith("/internal/v1/login-assessments")) {
                    return json("{\"challenge\":\"" + challenge.get() + "\"}");
                }
                if (path.startsWith("/turnstile")) {
                    return json("{\"success\":true}");
                }
                if (path.startsWith("/api/v1/auth/login")) {
                    String user = request.getBody().clone().readUtf8().contains("bob@") ? "bob" : "alice";
                    return json("{\"accessToken\":\"" + user + "\",\"refreshToken\":\"refresh-1\",\"expiresIn\":900}");
                }
                if (path.startsWith("/api/v1/users/me")) {
                    boolean bob = "Bearer bob".equals(request.getHeader(HttpHeaders.AUTHORIZATION));
                    return json(bob ? BOB_PROFILE : ALICE_PROFILE);
                }
                if (path.startsWith("/api/v1/me/logins") || path.startsWith("/api/v1/me/devices")) {
                    return json("[]");
                }
                return new MockResponse().setResponseCode(HttpStatus.NO_CONTENT.value());
            }
        });
        backend.start();
    }

    @AfterAll
    static void stopBackend() throws IOException {
        backend.shutdown();
    }

    @DynamicPropertySource
    static void backendProperties(DynamicPropertyRegistry registry) {
        String backendUri = "http://localhost:" + backend.getPort();
        registry.add("AUTH_SERVICE_URI", () -> backendUri);
        registry.add("RISK_SERVICE_URI", () -> backendUri);
        registry.add("DEVICE_SERVICE_URI", () -> backendUri);
        registry.add("CAPTCHA_VERIFY_URL", () -> backendUri + "/turnstile/v0/siteverify");
    }

    @BeforeEach
    void reset() {
        challenge.set("NONE");
    }

    @Test
    void aliceSignsInAndHerSessionLivesInRedis() {
        TestBrowser browser = new TestBrowser(port);

        ResponseEntity<String> login = browser.post("/bff/auth/login", ALICE_LOGIN);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(setCookie(browser, SESSION_COOKIE)).contains("HttpOnly").contains("SameSite=Strict");
        assertThat(setCookie(browser, DEVICE_COOKIE)).contains("HttpOnly").contains("SameSite=Strict");
        assertThat(redisTemplate.keys(SESSION_KEYS)).isNotEmpty();
        assertThat(browser.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void stepUpSignInSurvivesTheRoundTripThroughRedis() {
        challenge.set("STEP_UP");
        TestBrowser browser = new TestBrowser(port);

        ResponseEntity<String> login = browser.post("/bff/auth/login", ALICE_LOGIN);
        String pendingSessionId = browser.cookie(SESSION_COOKIE);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(browser.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<String> verified = browser.post("/bff/auth/verify", "{\"code\":\"" + sentCode() + "\"}");

        assertThat(verified.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(browser.cookie(SESSION_COOKIE)).as("session id renewed on sign-in").isNotEqualTo(pendingSessionId);
        assertThat(browser.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void signOutEndsTheSessionInRedis() {
        TestBrowser browser = new TestBrowser(port);
        browser.post("/bff/auth/login", ALICE_LOGIN);
        String sessionId = browser.cookie(SESSION_COOKIE);

        assertThat(browser.post("/bff/auth/logout", null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(sessionId).isNotNull();
        assertThat(browser.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        // The indexed repository keeps an expired copy briefly for expiry events; it can no longer be loaded
        assertThat(sessionRepository.findById(decode(sessionId))).isNull();
    }

    @Test
    void endingAlicesSessionsSignsOutAllHerBrowsersButNotBob() {
        TestBrowser laptop = new TestBrowser(port);
        TestBrowser phone = new TestBrowser(port);
        TestBrowser bob = new TestBrowser(port);
        laptop.post("/bff/auth/login", ALICE_LOGIN);
        phone.post("/bff/auth/login", ALICE_LOGIN);
        bob.post("/bff/auth/login", BOB_LOGIN);

        sessionTerminator.terminateAll(ALICE_ID);

        assertThat(laptop.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(phone.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(bob.get("/bff/logins").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private static String setCookie(TestBrowser browser, String name) {
        return browser.lastSetCookieHeaders().stream()
                .filter(header -> header.startsWith(name + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No Set-Cookie for " + name));
    }

    private String sentCode() {
        ArgumentCaptor<VerificationCodeRequestedEvent> event = ArgumentCaptor.forClass(VerificationCodeRequestedEvent.class);
        verify(verificationCodePublisher).publish(event.capture());
        return event.getValue().code();
    }

    /** Spring Session writes the session id Base64-encoded in the cookie. */
    private static String decode(String cookieValue) {
        return new String(Base64.getDecoder().decode(cookieValue), StandardCharsets.UTF_8);
    }

    private static MockResponse json(String body) {
        return new MockResponse()
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body);
    }
}
