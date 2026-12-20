package com.fabiomartins.accountguard.device.infrastructure.token;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues and verifies the device token kept in the browser cookie:
 * {@code deviceId.issuedAtEpochSeconds.keyId.signature}, signed with HMAC-SHA256.
 * Only this service holds the keys, so nobody else can mint a valid device id.
 */
@Component
public class DeviceTokenSigner {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = ".";
    private static final String SEPARATOR_PATTERN = "\\.";
    private static final int TOKEN_PARTS = 4;

    private final DeviceTokenProperties properties;

    public DeviceTokenSigner(DeviceTokenProperties properties) {
        if (!properties.keys().containsKey(properties.currentKey())) {
            throw new IllegalStateException("Current device token key is not configured: " + properties.currentKey());
        }
        this.properties = properties;
    }

    public String issue(UUID deviceId, Instant issuedAt) {
        String payload = String.join(SEPARATOR,
                deviceId.toString(), Long.toString(issuedAt.getEpochSecond()), properties.currentKey());
        return payload + SEPARATOR + sign(payload, properties.keys().get(properties.currentKey()));
    }

    public Optional<VerifiedDeviceToken> verify(String token) {
        if (token == null) {
            return Optional.empty();
        }
        String[] parts = token.split(SEPARATOR_PATTERN);
        if (parts.length != TOKEN_PARTS) {
            return Optional.empty();
        }
        String secret = properties.keys().get(parts[2]);
        if (secret == null) {
            return Optional.empty();
        }
        String payload = String.join(SEPARATOR, parts[0], parts[1], parts[2]);
        byte[] expected = sign(payload, secret).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = parts[3].getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, actual)) {
            return Optional.empty();
        }
        try {
            return Optional.of(new VerifiedDeviceToken(
                    UUID.fromString(parts[0]),
                    Instant.ofEpochSecond(Long.parseLong(parts[1])),
                    parts[2].equals(properties.currentKey())));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    public boolean needsRenewal(VerifiedDeviceToken token, Instant now) {
        return !token.signedWithCurrentKey() || token.issuedAt().plus(properties.renewAfter()).isBefore(now);
    }

    private static String sign(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException("HMAC-SHA256 is always available", impossible);
        }
    }
}
