package com.fabiomartins.accountguard.risk.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "known_devices")
@CompoundIndex(name = "user_device_idx", def = "{'userId': 1, 'deviceId': 1}", unique = true)
public class KnownDevice {

    @Id
    private String id;
    private UUID userId;
    private String deviceId;
    private String lastIpAddress;
    private String lastUserAgent;
    private Instant firstSeenAt;
    private Instant lastSeenAt;

    protected KnownDevice() {
        // required by Spring Data
    }

    private KnownDevice(UUID userId, String deviceId, Instant seenAt) {
        this.userId = userId;
        this.deviceId = deviceId;
        this.firstSeenAt = seenAt;
        this.lastSeenAt = seenAt;
    }

    public static KnownDevice firstSeen(UUID userId, String deviceId, String ipAddress, String userAgent, Instant seenAt) {
        KnownDevice device = new KnownDevice(userId, deviceId, seenAt);
        device.markSeen(ipAddress, userAgent, seenAt);
        return device;
    }

    public void markSeen(String ipAddress, String userAgent, Instant seenAt) {
        this.lastIpAddress = ipAddress;
        this.lastUserAgent = userAgent;
        if (lastSeenAt == null || seenAt.isAfter(lastSeenAt)) {
            this.lastSeenAt = seenAt;
        }
    }

    public String getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getLastIpAddress() {
        return lastIpAddress;
    }

    public String getLastUserAgent() {
        return lastUserAgent;
    }

    public Instant getFirstSeenAt() {
        return firstSeenAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }
}
