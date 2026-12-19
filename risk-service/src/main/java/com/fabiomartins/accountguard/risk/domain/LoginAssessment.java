package com.fabiomartins.accountguard.risk.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Document(collection = "login_assessments")
@CompoundIndex(name = "user_occurred_idx", def = "{'userId': 1, 'occurredAt': -1}")
public class LoginAssessment {

    @Id
    private String id;

    /** Unique to make event processing idempotent under at-least-once delivery. */
    @Indexed(unique = true)
    private UUID eventId;

    private UUID userId;
    private String deviceId;
    private String ipAddress;
    private String userAgent;
    private Instant occurredAt;
    private RiskLevel riskLevel;
    private Set<RiskReason> reasons;

    protected LoginAssessment() {
        // required by Spring Data
    }

    public LoginAssessment(UUID eventId, UUID userId, String deviceId, String ipAddress, String userAgent,
                           Instant occurredAt, RiskEvaluation evaluation) {
        this.eventId = eventId;
        this.userId = userId;
        this.deviceId = deviceId;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.occurredAt = occurredAt;
        this.riskLevel = evaluation.level();
        this.reasons = evaluation.reasons();
    }

    public String getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public Set<RiskReason> getReasons() {
        return reasons;
    }
}
