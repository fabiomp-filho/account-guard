package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.AuthTokens;
import com.fabiomartins.accountguard.bff.infrastructure.client.CaptchaVerifier;
import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import com.fabiomartins.accountguard.bff.infrastructure.client.LoginChallenge;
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
    private final CaptchaVerifier captchaVerifier;
    private final Clock clock;

    public SignInService(AuthServiceClient authServiceClient,
                         DeviceGuard deviceGuard,
                         CaptchaVerifier captchaVerifier,
                         Clock clock) {
        this.authServiceClient = authServiceClient;
        this.deviceGuard = deviceGuard;
        this.captchaVerifier = captchaVerifier;
        this.clock = clock;
    }

    public void register(String email, String password, String displayName) {
        authServiceClient.register(email, password, displayName);
    }

    /**
     * <ol>
     *   <li>Identify the device from its signed cookie (never from a browser-chosen id).</li>
     *   <li>Ask device-service which challenge applies; verify the CAPTCHA token only when
     *       one is required. The web app always sends a token, so the client cannot see
     *       whether it was challenged.</li>
     *   <li>Check the credentials with auth-service.</li>
     * </ol>
     * Every refusal ends in the same {@link LoginRejectedException}.
     */
    public SignedInUser login(LoginCommand command) {
        Optional<DeviceIdentity> device = deviceGuard.identify(command.deviceToken(), command.clientIp(), Map.of());
        String deviceId = device.map(identity -> identity.deviceId().toString()).orElse(UNIDENTIFIED_DEVICE);

        LoginChallenge challenge = deviceGuard.assess(device, command.clientIp(), command.email());
        if (challenge != LoginChallenge.NONE && !captchaVerifier.verify(command.captchaToken(), command.clientIp())) {
            deviceGuard.recordOutcome(device, command.clientIp(), command.email(), false);
            throw new LoginRejectedException();
        }

        AuthTokens tokens;
        try {
            tokens = authServiceClient.login(
                    command.email(), command.password(), deviceId, command.clientIp(), command.userAgent());
        } catch (DownstreamException rejected) {
            if (rejected.getStatus().value() != UNAUTHORIZED) {
                throw rejected;
            }
            deviceGuard.recordOutcome(device, command.clientIp(), command.email(), false);
            throw new LoginRejectedException();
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
