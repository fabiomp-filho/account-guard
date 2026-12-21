package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import org.springframework.stereotype.Service;

/**
 * Password and sign-in management. The rules live in auth-service (it owns credentials and
 * refresh tokens); the BFF only forwards the request with the session's access token.
 */
@Service
public class AccountSecurityService {

    private final AuthServiceClient authServiceClient;

    public AccountSecurityService(AuthServiceClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    public void changePassword(String accessToken, String currentPassword, String newPassword) {
        authServiceClient.changePassword(accessToken, currentPassword, newPassword);
    }

    public void signOutEverywhere(String accessToken) {
        authServiceClient.signOutEverywhere(accessToken);
    }

    public void requestPasswordReset(String email) {
        authServiceClient.requestPasswordReset(email);
    }

    public void resetPassword(String token, String newPassword) {
        authServiceClient.confirmPasswordReset(token, newPassword);
    }
}
