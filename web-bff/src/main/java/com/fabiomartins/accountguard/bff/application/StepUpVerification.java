package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodePublisher;
import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodeRequestedEvent;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * One-time codes for sign-ins that look risky even though the password was right.
 * The code is random, short-lived and limited in attempts; only a salted hash is kept.
 */
@Component
public class StepUpVerification {

    private static final int CODE_BOUND = 1_000_000;
    private static final String CODE_FORMAT = "%06d";
    private static final int SALT_BYTES = 16;
    private static final String HASH_ALGORITHM = "SHA-256";

    private final VerificationCodePublisher publisher;
    private final StepUpProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public StepUpVerification(VerificationCodePublisher publisher, StepUpProperties properties, Clock clock) {
        this.publisher = publisher;
        this.properties = properties;
        this.clock = clock;
    }

    public PendingSignIn start(UserProfile profile, TokenSession tokens, UUID deviceId, String deviceToken) {
        String code = CODE_FORMAT.formatted(random.nextInt(CODE_BOUND));
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        Instant expiresAt = clock.instant().plus(properties.codeTtl());

        publisher.publish(new VerificationCodeRequestedEvent(
                UUID.randomUUID(), profile.email(), profile.displayName(), code, expiresAt));
        return new PendingSignIn(profile, tokens, deviceId, deviceToken, salt, hash(salt, code), expiresAt,
                properties.maxAttempts());
    }

    public boolean isExpired(PendingSignIn pending) {
        return pending.isExpired(clock.instant());
    }

    public boolean matches(PendingSignIn pending, String code) {
        return code != null && MessageDigest.isEqual(pending.codeHash(), hash(pending.codeSalt(), code.strip()));
    }

    private static byte[] hash(byte[] salt, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            digest.update(salt);
            return digest.digest(code.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is always available", impossible);
        }
    }
}
