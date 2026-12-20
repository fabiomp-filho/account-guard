package com.fabiomartins.accountguard.device.application;

import com.fabiomartins.accountguard.device.domain.Challenge;
import com.fabiomartins.accountguard.device.domain.Device;
import com.fabiomartins.accountguard.device.domain.ReputationPolicy;
import com.fabiomartins.accountguard.device.domain.ReputationScore;
import com.fabiomartins.accountguard.device.domain.ReputationSignals;
import com.fabiomartins.accountguard.device.infrastructure.redis.DeviceStore;
import com.fabiomartins.accountguard.device.infrastructure.redis.ReputationCounters;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Decides, before the password is checked, which challenge a login attempt must pass.
 * Only the decision leaves this service; score and reasons go to logs and metrics.
 */
@Service
public class LoginReputationService {

    private static final Logger log = LoggerFactory.getLogger(LoginReputationService.class);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String CHALLENGE_METRIC = "account_guard.login.challenge";
    private static final String CHALLENGE_TAG = "challenge";

    private final DeviceStore deviceStore;
    private final ReputationCounters counters;
    private final ReputationPolicy policy;
    private final ReputationProperties properties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public LoginReputationService(DeviceStore deviceStore,
                                  ReputationCounters counters,
                                  ReputationPolicy policy,
                                  ReputationProperties properties,
                                  MeterRegistry meterRegistry,
                                  Clock clock) {
        this.deviceStore = deviceStore;
        this.counters = counters;
        this.policy = policy;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    public Challenge assess(UUID deviceId, String ipAddress, String email) {
        String accountKey = accountKey(email);
        Instant now = clock.instant();
        Optional<Device> device = deviceStore.find(deviceId);
        Duration deviceAge = device.map(known -> known.age(now)).orElse(Duration.ZERO);
        boolean recentlyReidentified = device
                .map(known -> known.reidentifiedWithin(properties.rules().newDeviceAge(), now))
                .orElse(false);

        ReputationSignals signals = counters.read(deviceId, deviceAge, recentlyReidentified, ipAddress, accountKey);
        counters.recordAttempt(deviceId, ipAddress, accountKey, properties.longWindow());

        ReputationScore score = policy.score(signals);
        Challenge challenge = policy.challengeFor(score);
        log.info("Login assessment device={} score={} reasons={} challenge={}",
                deviceId, score.value(), score.reasons(), challenge);
        meterRegistry.counter(CHALLENGE_METRIC, CHALLENGE_TAG, challenge.name()).increment();
        return challenge;
    }

    public void recordOutcome(UUID deviceId, String ipAddress, String email, boolean success) {
        String accountKey = accountKey(email);
        if (success) {
            counters.recordSuccess(deviceId, accountKey);
        } else {
            counters.recordFailure(deviceId, ipAddress, accountKey, properties.shortWindow());
        }
    }

    private String accountKey(String email) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(properties.accountKeySecret().getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(email.strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException("HMAC-SHA256 is always available", impossible);
        }
    }
}
