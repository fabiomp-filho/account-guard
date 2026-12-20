package com.fabiomartins.accountguard.risk.application;

import com.fabiomartins.accountguard.risk.domain.KnownDevice;
import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import com.fabiomartins.accountguard.risk.domain.RiskEvaluation;
import com.fabiomartins.accountguard.risk.domain.RiskLevel;
import com.fabiomartins.accountguard.risk.domain.RiskPolicy;
import com.fabiomartins.accountguard.risk.infrastructure.messaging.LoginFlaggedEvent;
import com.fabiomartins.accountguard.risk.infrastructure.messaging.LoginFlaggedPublisher;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.KnownDeviceRepository;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.LoginAssessmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class LoginRiskService {

    private static final Logger log = LoggerFactory.getLogger(LoginRiskService.class);

    private final LoginAssessmentRepository assessmentRepository;
    private final KnownDeviceRepository deviceRepository;
    private final LoginFlaggedPublisher flaggedPublisher;

    public LoginRiskService(LoginAssessmentRepository assessmentRepository,
                            KnownDeviceRepository deviceRepository,
                            LoginFlaggedPublisher flaggedPublisher) {
        this.assessmentRepository = assessmentRepository;
        this.deviceRepository = deviceRepository;
        this.flaggedPublisher = flaggedPublisher;
    }

    /**
     * Evaluates a login and remembers the device.
     * Redelivered events are skipped, so calling this twice with the same event is safe.
     *
     * @return the stored assessment, or empty if the event was already processed
     */
    public Optional<LoginAssessment> assess(LoginObservation login) {
        if (assessmentRepository.existsByEventId(login.eventId())) {
            log.debug("Skipping already processed login event {}", login.eventId());
            return Optional.empty();
        }

        Optional<KnownDevice> device = deviceRepository.findByUserIdAndDeviceId(login.userId(), login.deviceId());
        boolean userHasKnownDevices = device.isPresent() || deviceRepository.existsByUserId(login.userId());
        RiskEvaluation evaluation = RiskPolicy.evaluate(device, userHasKnownDevices, login.ipAddress());

        LoginAssessment assessment;
        try {
            assessment = assessmentRepository.save(new LoginAssessment(
                    login.eventId(), login.userId(), login.deviceId(), login.ipAddress(), login.userAgent(),
                    login.occurredAt(), evaluation));
        } catch (DuplicateKeyException concurrentDelivery) {
            return Optional.empty();
        }

        rememberDevice(device, login);

        if (evaluation.level() == RiskLevel.HIGH) {
            log.warn("High risk login for user {}: {}", login.userId(), evaluation.reasons());
            flaggedPublisher.publish(new LoginFlaggedEvent(
                    login.eventId(), login.userId(), login.email(), login.deviceId(), login.ipAddress(),
                    login.userAgent(), login.occurredAt(), evaluation.reasons()));
        }
        return Optional.of(assessment);
    }

    private void rememberDevice(Optional<KnownDevice> existing, LoginObservation login) {
        KnownDevice device = existing.orElseGet(() -> KnownDevice.firstSeen(
                login.userId(), login.deviceId(), login.ipAddress(), login.userAgent(), login.occurredAt()));
        device.markSeen(login.ipAddress(), login.userAgent(), login.occurredAt());
        deviceRepository.save(device);
    }
}
