package com.fabiomartins.accountguard.bff.infrastructure.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class RiskServiceClient {

    private static final String LOGINS_PATH = "/api/v1/me/logins?limit={limit}";
    private static final String DEVICES_PATH = "/api/v1/me/devices";

    private static final ParameterizedTypeReference<List<LoginActivity>> LOGIN_LIST = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<KnownDevice>> DEVICE_LIST = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;

    public RiskServiceClient(@Qualifier("riskServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public List<LoginActivity> recentLogins(String accessToken, int limit) {
        return restClient.get()
                .uri(LOGINS_PATH, limit)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .body(LOGIN_LIST);
    }

    public List<KnownDevice> devices(String accessToken) {
        return restClient.get()
                .uri(DEVICES_PATH)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .body(DEVICE_LIST);
    }
}
