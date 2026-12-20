package com.fabiomartins.accountguard.device.infrastructure.token;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceTokenSignerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Duration RENEW_AFTER = Duration.ofDays(7);
    private static final Map<String, String> KEYS = Map.of("k1", "first-secret", "k2", "second-secret");

    private final DeviceTokenSigner signer = new DeviceTokenSigner(new DeviceTokenProperties(KEYS, "k1", RENEW_AFTER));

    @Test
    void issuedTokenVerifiesToTheSameDevice() {
        UUID deviceId = UUID.randomUUID();

        VerifiedDeviceToken verified = signer.verify(signer.issue(deviceId, NOW)).orElseThrow();

        assertThat(verified.deviceId()).isEqualTo(deviceId);
        assertThat(verified.issuedAt()).isEqualTo(NOW);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = signer.issue(UUID.randomUUID(), NOW);
        String otherDevice = UUID.randomUUID() + token.substring(token.indexOf('.'));

        assertThat(signer.verify(otherDevice)).isEmpty();
        assertThat(signer.verify(token + "x")).isEmpty();
        assertThat(signer.verify("not-a-token")).isEmpty();
        assertThat(signer.verify(null)).isEmpty();
    }

    @Test
    void tokensSignedWithAnOlderKeyStillVerifyAndAreRenewed() {
        DeviceTokenSigner previous = new DeviceTokenSigner(new DeviceTokenProperties(KEYS, "k2", RENEW_AFTER));
        UUID deviceId = UUID.randomUUID();

        VerifiedDeviceToken verified = signer.verify(previous.issue(deviceId, NOW)).orElseThrow();

        assertThat(verified.deviceId()).isEqualTo(deviceId);
        assertThat(signer.needsRenewal(verified, NOW)).isTrue();
    }

    @Test
    void oldTokensAreRenewed() {
        VerifiedDeviceToken verified = signer.verify(signer.issue(UUID.randomUUID(), NOW)).orElseThrow();

        assertThat(signer.needsRenewal(verified, NOW.plus(Duration.ofDays(1)))).isFalse();
        assertThat(signer.needsRenewal(verified, NOW.plus(Duration.ofDays(8)))).isTrue();
    }
}
