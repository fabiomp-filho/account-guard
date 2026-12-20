package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.AuthTokens;
import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

@Service
public class SignInService {

    private static final Logger log = LoggerFactory.getLogger(SignInService.class);

    /** Sent to auth-service when device-service could not identify the device. */
    private static final String UNIDENTIFIED_DEVICE = "unidentified";
    private static final int UNAUTHORIZED = 401;

    private final AuthServiceClient authServiceClient;
    private final DeviceGuard deviceGuard;
    private final Clock clock;

    public SignInService(AuthServiceClient authServiceClient, DeviceGuard deviceGuard, Clock clock) {
        this.authServiceClient = authServiceClient;
        this.deviceGuard = deviceGuard;
        this.clock = clock;
    }

    public void register(String email, String password, String displayName) {
        authServiceClient.register(email, password, displayName);
    }

    /**
     * The device id comes from device-service (signed cookie), never from the browser,
     * so the risk analysis downstream cannot be fooled by a made-up device id.
     */
    public SignedInUser login(LoginCommand command) {
        Optional<DeviceIdentity> device = deviceGuard.identify(command.deviceToken(), command.clientIp(), Map.of());
        String deviceId = device.map(identity -> identity.deviceId().toString()).orElse(UNIDENTIFIED_DEVICE);

        AuthTokens tokens;
        try {
            tokens = authServiceClient.login(
                    command.email(), command.password(), deviceId, command.clientIp(), command.userAgent());
        } catch (DownstreamException rejected) {
            if (rejected.getStatus().value() == UNAUTHORIZED) {
                deviceGuard.recordOutcome(device, command.clientIp(), command.email(), false);
            }
            throw rejected;
        }
        deviceGuard.recordOutcome(device, command.clientIp(), command.email(), true);

        UserProfile profile = authServiceClient.profile(tokens.accessToken());
        return new SignedInUser(profile, TokenSession.from(tokens, clock.instant()), device);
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
