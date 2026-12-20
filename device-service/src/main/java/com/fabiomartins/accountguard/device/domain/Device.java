package com.fabiomartins.accountguard.device.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Device(
        UUID id,
        Instant firstSeenAt,
        Instant lastSeenAt,
        String network,
        Fingerprint fingerprint
) {

    public static Device first(Instant now, String network, Fingerprint fingerprint) {
        return new Device(UUID.randomUUID(), now, now, network, fingerprint);
    }

    /** Keeps the last known fingerprint when the request carried none. */
    public Device seen(Instant now, String currentNetwork, Fingerprint currentFingerprint) {
        Fingerprint latest = currentFingerprint.isEmpty() ? fingerprint : currentFingerprint;
        String latestNetwork = currentNetwork == null ? network : currentNetwork;
        return new Device(id, firstSeenAt, now, latestNetwork, latest);
    }

    public Duration age(Instant now) {
        return Duration.between(firstSeenAt, now);
    }
}
