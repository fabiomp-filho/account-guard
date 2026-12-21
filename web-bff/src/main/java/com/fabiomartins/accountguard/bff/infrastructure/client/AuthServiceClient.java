package com.fabiomartins.accountguard.bff.infrastructure.client;

import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class AuthServiceClient {

    private static final String REGISTER_PATH = "/api/v1/auth/register";
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final String LOGOUT_PATH = "/api/v1/auth/logout";
    private static final String PROFILE_PATH = "/api/v1/users/me";
    private static final String CHANGE_PASSWORD_PATH = "/api/v1/account/password";
    private static final String SIGN_OUT_EVERYWHERE_PATH = "/api/v1/account/sign-out-everywhere";
    private static final String PASSWORD_RESETS_PATH = "/api/v1/auth/password-resets";
    private static final String PASSWORD_RESET_CONFIRM_PATH = "/api/v1/auth/password-resets/confirm";

    private static final String EMAIL = "email";
    private static final String PASSWORD = "password";
    private static final String DISPLAY_NAME = "displayName";
    private static final String DEVICE_ID = "deviceId";
    private static final String REFRESH_TOKEN = "refreshToken";
    private static final String CURRENT_PASSWORD = "currentPassword";
    private static final String NEW_PASSWORD = "newPassword";
    private static final String RESET_TOKEN = "token";

    private final RestClient restClient;

    public AuthServiceClient(@Qualifier("authServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public void register(String email, String password, String displayName) {
        restClient.post()
                .uri(REGISTER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(EMAIL, email, PASSWORD, password, DISPLAY_NAME, displayName))
                .retrieve()
                .toBodilessEntity();
    }

    /**
     * The client IP and user agent are forwarded so the risk analysis sees the browser,
     * not the BFF.
     */
    public AuthTokens login(String email, String password, String deviceId, String clientIp, String userAgent) {
        return restClient.post()
                .uri(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header(EdgeHeaders.X_FORWARDED_FOR, clientIp)
                .header(HttpHeaders.USER_AGENT, userAgent)
                .body(Map.of(EMAIL, email, PASSWORD, password, DEVICE_ID, deviceId))
                .retrieve()
                .body(AuthTokens.class);
    }

    public AuthTokens refresh(String refreshToken) {
        return restClient.post()
                .uri(REFRESH_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(REFRESH_TOKEN, refreshToken))
                .retrieve()
                .body(AuthTokens.class);
    }

    public void logout(String refreshToken) {
        restClient.post()
                .uri(LOGOUT_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(REFRESH_TOKEN, refreshToken))
                .retrieve()
                .toBodilessEntity();
    }

    public UserProfile profile(String accessToken) {
        return restClient.get()
                .uri(PROFILE_PATH)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .body(UserProfile.class);
    }

    public void changePassword(String accessToken, String currentPassword, String newPassword) {
        restClient.post()
                .uri(CHANGE_PASSWORD_PATH)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(CURRENT_PASSWORD, currentPassword, NEW_PASSWORD, newPassword))
                .retrieve()
                .toBodilessEntity();
    }

    public void signOutEverywhere(String accessToken) {
        restClient.post()
                .uri(SIGN_OUT_EVERYWHERE_PATH)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .toBodilessEntity();
    }

    public void requestPasswordReset(String email) {
        restClient.post()
                .uri(PASSWORD_RESETS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(EMAIL, email))
                .retrieve()
                .toBodilessEntity();
    }

    public void confirmPasswordReset(String token, String newPassword) {
        restClient.post()
                .uri(PASSWORD_RESET_CONFIRM_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(RESET_TOKEN, token, NEW_PASSWORD, newPassword))
                .retrieve()
                .toBodilessEntity();
    }
}
