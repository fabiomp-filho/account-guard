package com.fabiomartins.accountguard.device.infrastructure.redis;

import com.fabiomartins.accountguard.device.domain.Device;
import com.fabiomartins.accountguard.device.domain.Fingerprint;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Devices as Redis hashes, plus an index of recent devices per network used to
 * re-identify a device that lost its cookie.
 */
@Component
public class DeviceStore {

    private static final String DEVICE_KEY_PREFIX = "device:";
    private static final String NETWORK_INDEX_PREFIX = "network-devices:";
    private static final String FIRST_SEEN = "firstSeenAt";
    private static final String LAST_SEEN = "lastSeenAt";
    private static final String NETWORK = "network";
    private static final String REIDENTIFIED = "reidentifiedAt";
    private static final String FINGERPRINT_PREFIX = "fp.";
    private static final Duration DEVICE_RETENTION = Duration.ofDays(400);
    private static final Duration NETWORK_INDEX_RETENTION = Duration.ofDays(30);
    private static final int MAX_CANDIDATES = 200;

    private final StringRedisTemplate redis;

    public DeviceStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Optional<Device> find(UUID id) {
        Map<Object, Object> fields = redis.opsForHash().entries(deviceKey(id));
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> fingerprint = new HashMap<>();
        fields.forEach((name, value) -> {
            String field = name.toString();
            if (field.startsWith(FINGERPRINT_PREFIX)) {
                fingerprint.put(field.substring(FINGERPRINT_PREFIX.length()), value.toString());
            }
        });
        return Optional.of(new Device(
                id,
                Instant.parse(fields.get(FIRST_SEEN).toString()),
                Instant.parse(fields.get(LAST_SEEN).toString()),
                (String) fields.get(NETWORK),
                new Fingerprint(fingerprint),
                fields.containsKey(REIDENTIFIED) ? Instant.parse(fields.get(REIDENTIFIED).toString()) : null));
    }

    public void save(Device device) {
        Map<String, String> fields = new HashMap<>();
        fields.put(FIRST_SEEN, device.firstSeenAt().toString());
        fields.put(LAST_SEEN, device.lastSeenAt().toString());
        if (device.network() != null) {
            fields.put(NETWORK, device.network());
        }
        if (device.reidentifiedAt() != null) {
            fields.put(REIDENTIFIED, device.reidentifiedAt().toString());
        }
        device.fingerprint().componentHashes().forEach((name, hash) -> fields.put(FINGERPRINT_PREFIX + name, hash));

        String key = deviceKey(device.id());
        redis.opsForHash().putAll(key, fields);
        redis.expire(key, DEVICE_RETENTION);

        if (device.network() != null) {
            String indexKey = NETWORK_INDEX_PREFIX + device.network();
            redis.opsForSet().add(indexKey, device.id().toString());
            redis.expire(indexKey, NETWORK_INDEX_RETENTION);
        }
    }

    public List<Device> recentOnNetwork(String network) {
        List<String> ids = redis.opsForSet().randomMembers(NETWORK_INDEX_PREFIX + network, MAX_CANDIDATES);
        if (ids == null) {
            return List.of();
        }
        return ids.stream().distinct()
                .map(UUID::fromString)
                .map(this::find)
                .flatMap(Optional::stream)
                .toList();
    }

    private static String deviceKey(UUID id) {
        return DEVICE_KEY_PREFIX + id;
    }
}
