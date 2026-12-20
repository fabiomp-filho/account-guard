package com.fabiomartins.accountguard.bff.infrastructure.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class DeviceServiceClient {

    private static final String IDENTIFY_PATH = "/internal/v1/devices/identify";
    private static final String ASSESSMENT_PATH = "/internal/v1/login-assessments";
    private static final String OUTCOME_PATH = "/internal/v1/login-outcomes";

    private static final String TOKEN = "token";
    private static final String IP_ADDRESS = "ipAddress";
    private static final String SIGNALS = "signals";
    private static final String DEVICE_ID = "deviceId";
    private static final String EMAIL = "email";
    private static final String SUCCESS = "success";

    private final RestClient restClient;

    public DeviceServiceClient(@Qualifier("deviceServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public DeviceIdentity identify(String token, String ipAddress, Map<String, String> signals) {
        Map<String, Object> body = new HashMap<>();
        body.put(TOKEN, token);
        body.put(IP_ADDRESS, ipAddress);
        body.put(SIGNALS, signals == null ? Map.of() : signals);
        return restClient.post()
                .uri(IDENTIFY_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(DeviceIdentity.class);
    }

    public LoginChallenge assess(UUID deviceId, String ipAddress, String email) {
        AssessmentResponse response = restClient.post()
                .uri(ASSESSMENT_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(DEVICE_ID, deviceId, IP_ADDRESS, ipAddress, EMAIL, email))
                .retrieve()
                .body(AssessmentResponse.class);
        return response == null ? LoginChallenge.CAPTCHA : response.challenge();
    }

    public void recordOutcome(UUID deviceId, String ipAddress, String email, boolean success) {
        restClient.post()
                .uri(OUTCOME_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(DEVICE_ID, deviceId, IP_ADDRESS, ipAddress, EMAIL, email, SUCCESS, success))
                .retrieve()
                .toBodilessEntity();
    }

    private record AssessmentResponse(LoginChallenge challenge) {
    }
}
