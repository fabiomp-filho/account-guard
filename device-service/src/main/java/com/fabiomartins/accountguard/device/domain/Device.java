package com.fabiomartins.accountguard.device.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * @param reidentifiedAt last time the device was recovered from its fingerprint instead of
 *                       its signed cookie, or {@code null}
 */
public record Device(
        UUID id,
        Instant firstSeenAt,
        Instant lastSeenAt,
        String network,
        Fingerprint fingerprint,
        Instant reidentifiedAt
) {

    public static Device first(Instant now, String network, Fingerprint fingerprint) {
        return new Device(UUID.randomUUID(), now, now, network, fingerprint, null);
    }

    /** Keeps the last known fingerprint when the request carried none. */
    public Device seen(Instant now, String currentNetwork, Fingerprint currentFingerprint) {
        Fingerprint latest = currentFingerprint.isEmpty() ? fingerprint : currentFingerprint;
        String latestNetwork = currentNetwork == null ? network : currentNetwork;
        return new Device(id, firstSeenAt, now, latestNetwork, latest, reidentifiedAt);
    }

    public Device reidentified(Instant now, String currentNetwork, Fingerprint currentFingerprint) {
        Device seen = seen(now, currentNetwork, currentFingerprint);
        return new Device(seen.id, seen.firstSeenAt, seen.lastSeenAt, seen.network, seen.fingerprint, now);
    }

    public boolean reidentifiedWithin(Duration period, Instant now) {
        return reidentifiedAt != null && Duration.between(reidentifiedAt, now).compareTo(period) < 0;
    }

    public Duration age(Instant now) {
        return Duration.between(firstSeenAt, now);
    }
}
