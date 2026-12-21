package com.fabiomartins.accountguard.bff;

import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodePublisher;
import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodeRequestedEvent;
import com.fabiomartins.accountguard.bff.infrastructure.session.UserSessionTerminator;
import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import jakarta.servlet.http.Cookie;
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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.autoconfigure.session.SessionAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false"})
@AutoConfigureMockMvc
class WebBffIntegrationTest {

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final String LOGOUT_PATH = "/api/v1/auth/logout";
    private static final String PROFILE_PATH = "/api/v1/users/me";
    private static final String LOGINS_PATH = "/api/v1/me/logins";
    private static final String IDENTIFY_PATH = "/internal/v1/devices/identify";
    private static final String ASSESSMENT_PATH = "/internal/v1/login-assessments";
    private static final String OUTCOME_PATH = "/internal/v1/login-outcomes";
    private static final String CHANGE_PASSWORD_PATH = "/api/v1/account/password";
    private static final String SIGN_OUT_EVERYWHERE_PATH = "/api/v1/account/sign-out-everywhere";
    private static final String PASSWORD_RESETS_PATH = "/api/v1/auth/password-resets";
    private static final String PASSWORD_RESET_CONFIRM_PATH = "/api/v1/auth/password-resets/confirm";
    private static final String WRONG_CURRENT_PASSWORD = "not-my-password";
    private static final String CAPTCHA_VERIFY_PATH = "/turnstile/v0/siteverify";
    private static final String VALID_CAPTCHA_TOKEN = "valid-captcha-token";
    private static final String DEVICE_COOKIE = "agd";
    private static final String DEVICE_ID = "7d4c2a10-8f3e-4b6a-9c1d-2e5f6a7b8c9d";
    private static final String DEVICE_TOKEN = DEVICE_ID + ".1766248800.k1.signature";
    private static final String WRONG_PASSWORD = "wrong-password";
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Test)";
    private static final String LOOPBACK_IP = "127.0.0.1";
    private static final String CONTENT_SECURITY_POLICY_HEADER = "Content-Security-Policy";
    private static final String USER_JSON =
            "{\"id\":\"6c1b8f8e-3c4e-4c2b-9b0e-5f6d7e8f9a0b\",\"email\":\"jane@example.com\",\"displayName\":\"Jane\",\"createdAt\":\"2026-01-01T10:00:00Z\"}";
    private static final String LOGINS_JSON =
            "[{\"deviceId\":\"" + DEVICE_ID + "\",\"ipAddress\":\"203.0.113.10\",\"userAgent\":\"Firefox\",\"occurredAt\":\"2026-01-01T10:00:00Z\",\"riskLevel\":\"HIGH\",\"reasons\":[\"NEW_DEVICE\"]}]";

    private static final MockWebServer backend = new MockWebServer();
    private static final AtomicLong loginTokenLifetimeSeconds = new AtomicLong(900);
    private static final AtomicReference<String> challenge = new AtomicReference<>("NONE");
    private static final List<RecordedRequest> received = new ArrayList<>();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VerificationCodePublisher verificationCodePublisher;

    // Spring Session is off in this test; RedisSessionIntegrationTest covers ending sessions
    @MockitoBean
    private UserSessionTerminator userSessionTerminator;

    @BeforeAll
    static void startBackend() throws IOException {
        backend.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                String path = request.getPath() == null ? "" : request.getPath();
                if (path.startsWith(LOGIN_PATH)) {
                    if (request.getBody().clone().readUtf8().contains(WRONG_PASSWORD)) {
                        return problem(HttpStatus.UNAUTHORIZED, "Invalid email or password");
                    }
                    return json(tokens("access-1", "refresh-1", loginTokenLifetimeSeconds.get()));
                }
                if (path.startsWith(REFRESH_PATH)) {
                    return json(tokens("access-2", "refresh-2", 900));
                }
                if (path.startsWith(LOGOUT_PATH)) {
                    return new MockResponse().setResponseCode(HttpStatus.NO_CONTENT.value());
                }
                if (path.startsWith(CHANGE_PASSWORD_PATH)) {
                    if (request.getBody().clone().readUtf8().contains(WRONG_CURRENT_PASSWORD)) {
                        return problem(HttpStatus.BAD_REQUEST, "Current password is incorrect");
                    }
                    return new MockResponse().setResponseCode(HttpStatus.NO_CONTENT.value());
                }
                if (path.startsWith(SIGN_OUT_EVERYWHERE_PATH) || path.startsWith(PASSWORD_RESET_CONFIRM_PATH)) {
                    return new MockResponse().setResponseCode(HttpStatus.NO_CONTENT.value());
                }
                if (path.startsWith(PASSWORD_RESETS_PATH)) {
                    return new MockResponse().setResponseCode(HttpStatus.ACCEPTED.value());
                }
                if (path.startsWith(PROFILE_PATH)) {
                    return json(USER_JSON);
                }
                if (path.startsWith(LOGINS_PATH)) {
                    return json(LOGINS_JSON);
                }
                if (path.startsWith(IDENTIFY_PATH)) {
                    return json("{\"deviceId\":\"" + DEVICE_ID + "\",\"token\":\"" + DEVICE_TOKEN + "\"}");
                }
                if (path.startsWith(ASSESSMENT_PATH)) {
                    return json("{\"challenge\":\"" + challenge.get() + "\"}");
                }
                if (path.startsWith(CAPTCHA_VERIFY_PATH)) {
                    boolean valid = request.getBody().clone().readUtf8().contains("response=" + VALID_CAPTCHA_TOKEN);
                    return json("{\"success\":" + valid + "}");
                }
                if (path.startsWith(OUTCOME_PATH)) {
                    return new MockResponse().setResponseCode(HttpStatus.NO_CONTENT.value());
                }
                return new MockResponse().setResponseCode(HttpStatus.NOT_FOUND.value());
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
        registry.add("CAPTCHA_VERIFY_URL", () -> backendUri + CAPTCHA_VERIFY_PATH);
    }

    @BeforeEach
    void reset() throws InterruptedException {
        loginTokenLifetimeSeconds.set(900);
        challenge.set("NONE");
        received.clear();
        drainBackend();
    }

    @Test
    void loginStartsSessionWithoutExposingTokens() throws Exception {
        Cookie csrf = csrfCookie();

        MvcResult result = mockMvc.perform(loginRequest(csrf, "s3cret-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jane@example.com"))
                .andExpect(content().string(not(containsString("access-1"))))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNotNull();
        RecordedRequest login = backendRequest(LOGIN_PATH);
        assertThat(login.getHeader(EdgeHeaders.X_FORWARDED_FOR)).isEqualTo(LOOPBACK_IP);
        assertThat(login.getHeader(HttpHeaders.USER_AGENT)).isEqualTo(BROWSER_USER_AGENT);
        assertThat(login.getBody().readUtf8()).as("device id comes from device-service").contains(DEVICE_ID);
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains(DEVICE_COOKIE + "=" + DEVICE_TOKEN).contains("HttpOnly");
        assertThat(backendRequest(OUTCOME_PATH).getBody().readUtf8()).contains("\"success\":true");
    }

    @Test
    void deviceEndpointSetsSignedCookieWithoutExposingTheId() throws Exception {
        Cookie csrf = csrfCookie();

        MvcResult result = mockMvc.perform(post("/bff/device")
                        .cookie(csrf)
                        .header(EdgeHeaders.CSRF_HEADER, csrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signals\":{\"timezone\":\"America/Fortaleza\"}}"))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).isEmpty();
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains(DEVICE_COOKIE + "=" + DEVICE_TOKEN);
        assertThat(backendRequest(IDENTIFY_PATH).getBody().readUtf8()).contains(LOOPBACK_IP).contains("America/Fortaleza");
    }

    @Test
    void presentedDeviceCookieIsVerifiedByDeviceService() throws Exception {
        mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password").cookie(new Cookie(DEVICE_COOKIE, DEVICE_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        assertThat(backendRequest(IDENTIFY_PATH).getBody().readUtf8()).contains(DEVICE_TOKEN);
    }

    @Test
    void unchallengedLoginDoesNotVerifyCaptcha() throws Exception {
        mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password")).andExpect(status().isOk());

        assertThat(backendRequests(CAPTCHA_VERIFY_PATH)).isEmpty();
    }

    @Test
    void challengedLoginWithoutValidCaptchaLooksLikeAWrongPassword() throws Exception {
        String wrongPassword = mockMvc.perform(loginRequest(csrfCookie(), WRONG_PASSWORD))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        backendRequests("");
        received.clear();
        challenge.set("CAPTCHA");

        String failedCaptcha = mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password")
                        .header(EdgeHeaders.CAPTCHA_TOKEN, "forged-token"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(failedCaptcha).isEqualTo(wrongPassword);
        assertThat(backendRequests(LOGIN_PATH)).as("credentials not checked").isEmpty();
    }

    @Test
    void challengedLoginWithValidCaptchaSignsIn() throws Exception {
        challenge.set("CAPTCHA");

        mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password").header(EdgeHeaders.CAPTCHA_TOKEN, VALID_CAPTCHA_TOKEN))
                .andExpect(status().isOk());

        assertThat(backendRequest(CAPTCHA_VERIFY_PATH).getBody().readUtf8()).contains("remoteip=" + LOOPBACK_IP);
    }

    @Test
    void riskiestLoginWaitsForTheEmailedCode() throws Exception {
        challenge.set("STEP_UP");

        MvcResult login = mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password")
                        .header(EdgeHeaders.CAPTCHA_TOKEN, VALID_CAPTCHA_TOKEN))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(get("/bff/logins").session(session)).andExpect(status().isUnauthorized());

        mockMvc.perform(verifyRequest(session, sentCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jane@example.com"));
    }

    @Test
    void wrongCodesEndThePendingSignInAndRevokeItsTokens() throws Exception {
        challenge.set("STEP_UP");
        MockHttpSession session = (MockHttpSession) mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password")
                        .header(EdgeHeaders.CAPTCHA_TOKEN, VALID_CAPTCHA_TOKEN))
                .andExpect(status().isAccepted())
                .andReturn().getRequest().getSession(false);
        String wrongCode = sentCode().equals("000000") ? "111111" : "000000";

        for (int attempt = 0; attempt < 4; attempt++) {
            mockMvc.perform(verifyRequest(session, wrongCode)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(verifyRequest(session, wrongCode)).andExpect(status().isUnauthorized());
        mockMvc.perform(verifyRequest(session, sentCode())).andExpect(status().isUnauthorized());

        assertThat(backendRequest(LOGOUT_PATH).getBody().readUtf8()).contains("refresh-1");
    }

    @Test
    void webAppGetsOnlyThePublicCaptchaKey() throws Exception {
        mockMvc.perform(get("/bff/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.captchaSiteKey").isNotEmpty())
                .andExpect(content().string(not(containsString("secret"))));
    }

    @Test
    void stateChangingRequestWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/bff/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("s3cret-password")))
                .andExpect(status().isForbidden());
    }

    @Test
    void accountEndpointsRequireSession() throws Exception {
        mockMvc.perform(get("/bff/logins")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidCredentialsArePassedThroughWithoutSession() throws Exception {
        MvcResult result = mockMvc.perform(loginRequest(csrfCookie(), WRONG_PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(backendRequest(OUTCOME_PATH).getBody().readUtf8()).contains("\"success\":false");
    }

    @Test
    void sessionCallsServicesWithAccessToken() throws Exception {
        MockHttpSession session = signIn();

        mockMvc.perform(get("/bff/logins").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].riskLevel").value("HIGH"))
                .andExpect(jsonPath("$[0].currentDevice").value(true));

        assertThat(backendRequest(LOGINS_PATH).getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer access-1");
    }

    @Test
    void expiringAccessTokenIsRefreshedOnce() throws Exception {
        loginTokenLifetimeSeconds.set(0);
        MockHttpSession session = signIn();

        mockMvc.perform(get("/bff/logins").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/bff/logins").session(session)).andExpect(status().isOk());

        assertThat(backendRequests(REFRESH_PATH)).hasSize(1);
        assertThat(backendRequests(LOGINS_PATH))
                .allSatisfy(request -> assertThat(request.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer access-2"));
    }

    @Test
    void logoutRevokesRefreshTokenAndEndsSession() throws Exception {
        MockHttpSession session = signIn();
        Cookie csrf = csrfCookie();

        mockMvc.perform(post("/bff/auth/logout").session(session).cookie(csrf)
                        .header(EdgeHeaders.CSRF_HEADER, csrf.getValue()))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        assertThat(backendRequest(LOGOUT_PATH).getBody().readUtf8()).contains("refresh-1");
    }

    @Test
    void changingThePasswordForwardsTheAccessTokenAndEndsTheSession() throws Exception {
        MockHttpSession session = signIn();

        mockMvc.perform(withCsrf(post("/bff/account/password").session(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"s3cret-password\",\"newPassword\":\"brand-new-passphrase\"}"))
                .andExpect(status().isNoContent());

        RecordedRequest forwarded = backendRequest(CHANGE_PASSWORD_PATH);
        assertThat(forwarded.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer access-1");
        assertThat(forwarded.getBody().readUtf8()).contains("brand-new-passphrase");
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void wrongCurrentPasswordKeepsTheSession() throws Exception {
        MockHttpSession session = signIn();

        mockMvc.perform(withCsrf(post("/bff/account/password").session(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + WRONG_CURRENT_PASSWORD + "\",\"newPassword\":\"brand-new-passphrase\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Current password is incorrect"));

        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void signOutEverywhereEndsThisSessionToo() throws Exception {
        MockHttpSession session = signIn();

        mockMvc.perform(withCsrf(post("/bff/account/sign-out-everywhere").session(session)))
                .andExpect(status().isNoContent());

        assertThat(backendRequest(SIGN_OUT_EVERYWHERE_PATH).getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer access-1");
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void passwordResetWorksWithoutASession() throws Exception {
        mockMvc.perform(withCsrf(post("/bff/auth/password-resets"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jane@example.com\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(withCsrf(post("/bff/auth/password-resets/confirm"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"reset-token\",\"newPassword\":\"brand-new-passphrase\"}"))
                .andExpect(status().isNoContent());

        // The confirm path shares the request path's prefix: the first match is the request
        assertThat(backendRequests(PASSWORD_RESETS_PATH).getFirst().getBody().readUtf8()).contains("jane@example.com");
        assertThat(backendRequest(PASSWORD_RESET_CONFIRM_PATH).getBody().readUtf8()).contains("reset-token");
    }

    @Test
    void responsesCarryContentSecurityPolicy() throws Exception {
        mockMvc.perform(get("/bff/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(CONTENT_SECURITY_POLICY_HEADER, containsString("script-src 'self'")));
    }

    private String sentCode() {
        ArgumentCaptor<VerificationCodeRequestedEvent> event = ArgumentCaptor.forClass(VerificationCodeRequestedEvent.class);
        verify(verificationCodePublisher, atLeastOnce()).publish(event.capture());
        return event.getValue().code();
    }

    private MockHttpServletRequestBuilder verifyRequest(MockHttpSession session, String code) throws Exception {
        Cookie csrf = csrfCookie();
        return post("/bff/auth/verify")
                .session(session)
                .cookie(csrf)
                .header(EdgeHeaders.CSRF_HEADER, csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\"}");
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request) throws Exception {
        Cookie csrf = csrfCookie();
        return request.cookie(csrf).header(EdgeHeaders.CSRF_HEADER, csrf.getValue());
    }

    private MockHttpSession signIn() throws Exception {
        MvcResult result = mockMvc.perform(loginRequest(csrfCookie(), "s3cret-password"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Cookie csrfCookie() throws Exception {
        Cookie cookie = mockMvc.perform(get("/bff/session")).andReturn().getResponse().getCookie(EdgeHeaders.CSRF_COOKIE);
        assertThat(cookie).as("CSRF cookie issued to the app").isNotNull();
        return cookie;
    }

    private static MockHttpServletRequestBuilder loginRequest(Cookie csrf, String password) {
        return post("/bff/auth/login")
                .cookie(csrf)
                .header(EdgeHeaders.CSRF_HEADER, csrf.getValue())
                .header(HttpHeaders.USER_AGENT, BROWSER_USER_AGENT)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(password));
    }

    private static String loginBody(String password) {
        return "{\"email\":\"jane@example.com\",\"password\":\"" + password + "\"}";
    }

    private static MockResponse json(String body) {
        return new MockResponse()
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body);
    }

    private static MockResponse problem(HttpStatus status, String detail) {
        return new MockResponse()
                .setResponseCode(status.value())
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .setBody("{\"status\":" + status.value() + ",\"detail\":\"" + detail + "\"}");
    }

    private static String tokens(String access, String refresh, long expiresIn) {
        return "{\"accessToken\":\"" + access + "\",\"refreshToken\":\"" + refresh
                + "\",\"tokenType\":\"Bearer\",\"expiresIn\":" + expiresIn + "}";
    }

    private static void drainBackend() throws InterruptedException {
        while (backend.takeRequest(10, TimeUnit.MILLISECONDS) != null) {
            // discard requests from previous tests
        }
    }

    private static List<RecordedRequest> backendRequests(String pathPrefix) throws InterruptedException {
        RecordedRequest request;
        while ((request = backend.takeRequest(100, TimeUnit.MILLISECONDS)) != null) {
            received.add(request);
        }
        return received.stream()
                .filter(recorded -> recorded.getPath() != null && recorded.getPath().startsWith(pathPrefix))
                .toList();
    }

    private static RecordedRequest backendRequest(String pathPrefix) throws InterruptedException {
        List<RecordedRequest> matches = backendRequests(pathPrefix);
        assertThat(matches).as("request to %s", pathPrefix).isNotEmpty();
        return matches.getLast();
    }
}
