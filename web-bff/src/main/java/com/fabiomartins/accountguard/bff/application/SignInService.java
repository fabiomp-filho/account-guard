package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.AuthTokens;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class SignInService {

    private static final Logger log = LoggerFactory.getLogger(SignInService.class);

    private final AuthServiceClient authServiceClient;
    private final Clock clock;

    public SignInService(AuthServiceClient authServiceClient, Clock clock) {
        this.authServiceClient = authServiceClient;
        this.clock = clock;
    }

    public UserProfile register(String email, String password, String displayName) {
        return authServiceClient.register(email, password, displayName);
    }

    public SignedInUser login(LoginCommand command) {
        AuthTokens tokens = authServiceClient.login(
                command.email(), command.password(), command.deviceId(), command.clientIp(), command.userAgent());
        UserProfile profile = authServiceClient.profile(tokens.accessToken());
        return new SignedInUser(profile, TokenSession.from(tokens, clock.instant()));
    }

    /**
     * Revokes the refresh token. Failure is logged and ignored: the session is ended
     * anyway, and the token expires on its own.
     */
    public void logout(TokenSession tokens) {
        try {
            authServiceClient.logout(tokens.refreshToken());
        } catch (DownstreamException revokeFailed) {
            log.warn("Could not revoke refresh token on logout: {}", revokeFailed.getStatus());
        }
    }
}
