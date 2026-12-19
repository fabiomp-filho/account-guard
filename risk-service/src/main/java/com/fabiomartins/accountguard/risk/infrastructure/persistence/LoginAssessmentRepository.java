package com.fabiomartins.accountguard.risk.infrastructure.persistence;

import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.UUID;

public interface LoginAssessmentRepository extends MongoRepository<LoginAssessment, String> {

    boolean existsByEventId(UUID eventId);

    List<LoginAssessment> findByUserIdOrderByOccurredAtDesc(UUID userId, Pageable pageable);
}
