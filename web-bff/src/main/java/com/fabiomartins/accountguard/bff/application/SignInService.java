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
    private final StepUpVerification stepUpVerification;
    private final Clock clock;

    public SignInService(AuthServiceClient authServiceClient,
                         DeviceGuard deviceGuard,
                         CaptchaVerifier captchaVerifier,
                         StepUpVerification stepUpVerification,
                         Clock clock) {
        this.authServiceClient = authServiceClient;
        this.deviceGuard = deviceGuard;
        this.captchaVerifier = captchaVerifier;
        this.stepUpVerification = stepUpVerification;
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
     *   <li>For the riskiest attempts, a right password is not enough: a one-time code is
     *       emailed to the account owner and the sign-in waits for it.</li>
     * </ol>
     * Every refusal ends in the same {@link LoginRejectedException}.
     */
    public LoginResult login(LoginCommand command) {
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
        UserProfile profile = authServiceClient.profile(tokens.accessToken());
        TokenSession tokenSession = TokenSession.from(tokens, clock.instant());

        if (challenge == LoginChallenge.STEP_UP) {
            return new LoginResult.VerificationRequired(stepUpVerification.start(profile, tokenSession,
                    device.map(DeviceIdentity::deviceId).orElse(null),
                    device.map(DeviceIdentity::token).orElse(null)));
        }
        deviceGuard.recordOutcome(device, command.clientIp(), command.email(), true);
        return new LoginResult.SignedIn(new SignedInUser(profile, tokenSession, device));
    }

    public VerificationResult verify(PendingSignIn pending, String code, String clientIp) {
        Optional<DeviceIdentity> device = Optional.ofNullable(pending.deviceId())
                .map(deviceId -> new DeviceIdentity(deviceId, pending.deviceToken()));
        String email = pending.profile().email();

        if (stepUpVerification.isExpired(pending)) {
            discard(pending, device, clientIp);
            return new VerificationResult.Discarded();
        }
        if (stepUpVerification.matches(pending, code)) {
            deviceGuard.recordOutcome(device, clientIp, email, true);
            return new VerificationResult.Verified(new SignedInUser(pending.profile(), pending.tokens(), device));
        }
        PendingSignIn remaining = pending.withOneAttemptLess();
        if (remaining.attemptsLeft() <= 0) {
            discard(pending, device, clientIp);
            return new VerificationResult.Discarded();
        }
        return new VerificationResult.WrongCode(remaining);
    }

    private void discard(PendingSignIn pending, Optional<DeviceIdentity> device, String clientIp) {
        logout(pending.tokens());
        deviceGuard.recordOutcome(device, clientIp, pending.profile().email(), false);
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
