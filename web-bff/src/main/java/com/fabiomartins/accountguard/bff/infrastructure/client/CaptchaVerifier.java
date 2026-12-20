package com.fabiomartins.accountguard.bff.infrastructure.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Verifies a Turnstile token with Cloudflare. Fails closed: any error counts as not verified.
 */
@Component
public class CaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(CaptchaVerifier.class);

    private static final String SECRET = "secret";
    private static final String RESPONSE = "response";
    private static final String REMOTE_IP = "remoteip";

    private final RestClient restClient;
    private final CaptchaProperties properties;

    public CaptchaVerifier(RestClient.Builder builder, CaptchaProperties properties) {
        this.restClient = builder.clone().build();
        this.properties = properties;
    }

    public boolean verify(String token, String clientIp) {
        if (token == null || token.isBlank()) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add(SECRET, properties.secretKey());
        form.add(RESPONSE, token);
        form.add(REMOTE_IP, clientIp);
        try {
            VerificationResult result = restClient.post()
                    .uri(properties.verifyUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(VerificationResult.class);
            return result != null && result.success();
        } catch (RestClientException unavailable) {
            log.warn("CAPTCHA verification unavailable: {}", unavailable.getMessage());
            return false;
        }
    }

    private record VerificationResult(boolean success) {
    }
}
