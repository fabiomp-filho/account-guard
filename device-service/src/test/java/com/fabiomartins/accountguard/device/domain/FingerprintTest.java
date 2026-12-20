package com.fabiomartins.accountguard.device.domain;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FingerprintTest {

    private static final int MINIMUM_SHARED = 4;
    private static final Map<String, String> BROWSER = Map.of(
            "userAgent", "Mozilla/5.0 Chrome/131.0",
            "language", "pt-BR",
            "timezone", "America/Fortaleza",
            "screen", "1920x1080x24",
            "platform", "Win32",
            "canvas", "3f9a");

    @Test
    void storesOnlyHashes() {
        Fingerprint fingerprint = Fingerprint.of(BROWSER);

        assertThat(fingerprint.componentHashes().values()).noneMatch(BROWSER::containsValue);
    }

    @Test
    void browserUpdateKeepsHighSimilarity() {
        Map<String, String> updated = new HashMap<>(BROWSER);
        updated.put("userAgent", "Mozilla/5.0 Chrome/132.0");

        double similarity = Fingerprint.of(BROWSER).similarity(Fingerprint.of(updated), MINIMUM_SHARED);

        assertThat(similarity).isEqualTo(5.0 / 6);
    }

    @Test
    void requiredComponentsMustBeEqual() {
        Map<String, String> otherMachine = new HashMap<>(BROWSER);
        otherMachine.put("canvas", "77c1");

        assertThat(Fingerprint.of(BROWSER).sharesAll(Fingerprint.of(BROWSER), Set.of("canvas"))).isTrue();
        assertThat(Fingerprint.of(BROWSER).sharesAll(Fingerprint.of(otherMachine), Set.of("canvas"))).isFalse();
        assertThat(Fingerprint.of(BROWSER).sharesAll(Fingerprint.of(Map.of("language", "pt-BR")), Set.of("canvas")))
                .isFalse();
    }

    @Test
    void tooFewSharedSignalsCannotMatch() {
        Fingerprint partial = Fingerprint.of(Map.of("language", "pt-BR", "timezone", "America/Fortaleza"));

        assertThat(Fingerprint.of(BROWSER).similarity(partial, MINIMUM_SHARED)).isZero();
    }
}
