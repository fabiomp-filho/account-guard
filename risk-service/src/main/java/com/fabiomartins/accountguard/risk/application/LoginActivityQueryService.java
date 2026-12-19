package com.fabiomartins.accountguard.risk.application;

import com.fabiomartins.accountguard.risk.domain.KnownDevice;
import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.KnownDeviceRepository;
import com.fabiomartins.accountguard.risk.infrastructure.persistence.LoginAssessmentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class LoginActivityQueryService {

    private final LoginAssessmentRepository assessmentRepository;
    private final KnownDeviceRepository deviceRepository;

    public LoginActivityQueryService(LoginAssessmentRepository assessmentRepository,
                                     KnownDeviceRepository deviceRepository) {
        this.assessmentRepository = assessmentRepository;
        this.deviceRepository = deviceRepository;
    }

    public List<LoginAssessment> recentLogins(UUID userId, int limit) {
        return assessmentRepository.findByUserIdOrderByOccurredAtDesc(userId, PageRequest.of(0, limit));
    }

    public List<KnownDevice> devices(UUID userId) {
        return deviceRepository.findByUserIdOrderByLastSeenAtDesc(userId);
    }
}
