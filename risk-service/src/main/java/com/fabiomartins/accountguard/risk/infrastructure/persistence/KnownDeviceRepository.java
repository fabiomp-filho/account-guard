package com.fabiomartins.accountguard.risk.infrastructure.persistence;

import com.fabiomartins.accountguard.risk.domain.KnownDevice;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KnownDeviceRepository extends MongoRepository<KnownDevice, String> {

    Optional<KnownDevice> findByUserIdAndDeviceId(UUID userId, String deviceId);

    boolean existsByUserId(UUID userId);

    List<KnownDevice> findByUserIdOrderByLastSeenAtDesc(UUID userId);
}
