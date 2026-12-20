package com.fabiomartins.accountguard.device.application;

import com.fabiomartins.accountguard.device.domain.Device;
import com.fabiomartins.accountguard.device.domain.Fingerprint;
import com.fabiomartins.accountguard.device.domain.NetworkPrefix;
import com.fabiomartins.accountguard.device.infrastructure.redis.DeviceStore;
import com.fabiomartins.accountguard.device.infrastructure.token.DeviceTokenSigner;
import com.fabiomartins.accountguard.device.infrastructure.token.VerifiedDeviceToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Returns the same device id for the same browser.
 *
 * <ol>
 *   <li>Valid signed token: its device id is used, and the token is re-signed when old.</li>
 *   <li>No token (cookies cleared, private window): the device is re-identified only when a
 *       device seen on the same network has a very similar fingerprint.</li>
 *   <li>Otherwise a new device is created. New devices start with a worse reputation.</li>
 * </ol>
 * The fingerprint never identifies a device on its own: identical machines collide and
 * the signals can be forged. It only helps recover an id that already exists, and a
 * recovered device is not fully trusted for a while (see the reputation rules).
 */
@Service
public class DeviceIdentificationService {

    private static final Logger log = LoggerFactory.getLogger(DeviceIdentificationService.class);

    /** Only these browser signals are accepted; anything else is dropped. */
    private static final Set<String> ACCEPTED_SIGNALS =
            Set.of("userAgent", "language", "timezone", "screen", "platform", "canvas", "hardwareConcurrency");
    private static final int MAX_SIGNAL_LENGTH = 512;

    private final DeviceStore deviceStore;
    private final DeviceTokenSigner tokenSigner;
    private final IdentificationProperties properties;
    private final Clock clock;

    public DeviceIdentificationService(DeviceStore deviceStore,
                                       DeviceTokenSigner tokenSigner,
                                       IdentificationProperties properties,
                                       Clock clock) {
        this.deviceStore = deviceStore;
        this.tokenSigner = tokenSigner;
        this.properties = properties;
        this.clock = clock;
    }

    public DeviceIdentification identify(String presentedToken, String ipAddress, Map<String, String> signals) {
        Instant now = clock.instant();
        String network = NetworkPrefix.of(ipAddress).orElse(null);
        Fingerprint fingerprint = Fingerprint.of(acceptedSignals(signals));

        Optional<VerifiedDeviceToken> verified = tokenSigner.verify(presentedToken);
        if (verified.isPresent()) {
            VerifiedDeviceToken token = verified.get();
            Device device = deviceStore.find(token.deviceId())
                    .orElseGet(() -> new Device(token.deviceId(), token.issuedAt(), now, network, fingerprint, null))
                    .seen(now, network, fingerprint);
            deviceStore.save(device);
            String cookieToken = tokenSigner.needsRenewal(token, now) ? tokenSigner.issue(device.id(), now) : presentedToken;
            return new DeviceIdentification(device.id(), cookieToken);
        }

        Device device = reidentify(network, fingerprint)
                .map(known -> known.reidentified(now, network, fingerprint))
                .orElseGet(() -> Device.first(now, network, fingerprint));
        deviceStore.save(device);
        return new DeviceIdentification(device.id(), tokenSigner.issue(device.id(), now));
    }

    private Optional<Device> reidentify(String network, Fingerprint fingerprint) {
        if (network == null || fingerprint.isEmpty()) {
            return Optional.empty();
        }
        Optional<Device> match = deviceStore.recentOnNetwork(network).stream()
                .filter(candidate -> candidate.fingerprint().sharesAll(fingerprint, properties.requiredSignals()))
                .filter(candidate -> similarity(candidate, fingerprint) >= properties.similarityThreshold())
                .max(Comparator.comparingDouble(candidate -> similarity(candidate, fingerprint)));
        match.ifPresent(device -> log.info("Device {} re-identified by fingerprint", device.id()));
        return match;
    }

    private double similarity(Device candidate, Fingerprint fingerprint) {
        return candidate.fingerprint().similarity(fingerprint, properties.minimumSharedSignals());
    }

    private static Map<String, String> acceptedSignals(Map<String, String> signals) {
        Map<String, String> accepted = new LinkedHashMap<>();
        if (signals == null) {
            return accepted;
        }
        signals.forEach((name, value) -> {
            if (ACCEPTED_SIGNALS.contains(name) && value != null) {
                accepted.put(name, value.length() > MAX_SIGNAL_LENGTH ? value.substring(0, MAX_SIGNAL_LENGTH) : value);
            }
        });
        return accepted;
    }
}
