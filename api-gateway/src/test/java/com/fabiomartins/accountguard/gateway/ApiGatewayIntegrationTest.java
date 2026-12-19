package com.fabiomartins.accountguard.gateway;

import com.fabiomartins.accountguard.gateway.web.EdgeHeaders;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
class ApiGatewayIntegrationTest {

    private static final String ISSUER = "account-guard-auth";
    private static final String JWKS_PATH = "/.well-known/jwks.json";
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String LOGINS_PATH = "/api/v1/me/logins";
    private static final String TRACE_ID_PATTERN = "[0-9a-f]{32}";
    private static final String FORGED_TRACE_ID = "0af7651916cd43dd8448eb211c80319c";
    private static final String FORGED_TRACEPARENT = "00-" + FORGED_TRACE_ID + "-b7ad6b7169203331-01";
    private static final String FORGED_CLIENT_IP = "203.0.113.66";
    private static final String LOOPBACK_IP = "127.0.0.1";

    private static final MockWebServer backend = new MockWebServer();
    private static RSAKey signingKey;

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeAll
    static void startBackend() throws IOException, JOSEException {
        signingKey = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        String jwks = new JWKSet(signingKey.toPublicJWK()).toString();
        backend.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                MockResponse response = new MockResponse()
                        .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                return JWKS_PATH.equals(request.getPath()) ? response.setBody(jwks) : response.setBody("{}");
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
    }

    @BeforeEach
    void drainRecordedRequests() throws InterruptedException {
        while (backend.takeRequest(10, TimeUnit.MILLISECONDS) != null) {
            // discard requests left by previous tests
        }
    }

    @Test
    void publicLoginIsRoutedWithoutToken() throws InterruptedException {
        ResponseEntity<String> response = restTemplate.postForEntity(LOGIN_PATH, jsonBody(new HttpHeaders()), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(nextProxiedRequest().getPath()).isEqualTo(LOGIN_PATH);
    }

    @Test
    void protectedRouteWithoutTokenIsRejectedWithTraceId() {
        ResponseEntity<String> response = restTemplate.getForEntity(LOGINS_PATH, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst(EdgeHeaders.TRACE_ID)).matches(TRACE_ID_PATTERN);
    }

    @Test
    void protectedRouteWithValidTokenIsRoutedInTheSameTrace() throws InterruptedException {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(validToken());

        ResponseEntity<String> response = restTemplate.exchange(LOGINS_PATH, HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        String traceId = response.getHeaders().getFirst(EdgeHeaders.TRACE_ID);
        RecordedRequest proxied = nextProxiedRequest();
        assertThat(proxied.getPath()).isEqualTo(LOGINS_PATH);
        assertThat(proxied.getHeader(HttpHeaders.AUTHORIZATION)).startsWith("Bearer ");
        assertThat(proxied.getHeader(EdgeHeaders.TRACEPARENT)).contains(traceId);
    }

    @Test
    void clientCannotForgeTraceContextOrIpAddress() throws InterruptedException {
        HttpHeaders headers = new HttpHeaders();
        headers.set(EdgeHeaders.TRACEPARENT, FORGED_TRACEPARENT);
        headers.set(EdgeHeaders.X_FORWARDED_FOR, FORGED_CLIENT_IP);

        ResponseEntity<String> response = restTemplate.postForEntity(LOGIN_PATH, jsonBody(headers), String.class);

        assertThat(response.getHeaders().getFirst(EdgeHeaders.TRACE_ID)).isNotEqualTo(FORGED_TRACE_ID);
        RecordedRequest proxied = nextProxiedRequest();
        assertThat(proxied.getHeader(EdgeHeaders.TRACEPARENT)).doesNotContain(FORGED_TRACE_ID);
        assertThat(proxied.getHeaders().values(EdgeHeaders.X_FORWARDED_FOR)).containsExactly(LOOPBACK_IP);
    }

    private static HttpEntity<String> jsonBody(HttpHeaders headers) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>("{}", headers);
    }

    private static RecordedRequest nextProxiedRequest() throws InterruptedException {
        RecordedRequest request;
        do {
            request = backend.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request).as("request reached the backend").isNotNull();
        } while (JWKS_PATH.equals(request.getPath()));
        return request;
    }

    private static String validToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKey.getKeyID()).build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)))
                .encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }
}
