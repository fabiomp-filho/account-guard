package com.fabiomartins.accountguard.device.infrastructure.redis;

import com.fabiomartins.accountguard.device.domain.ReputationSignals;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Sliding counters behind the reputation score. Every key expires on its own.
 * Accounts are stored only as keyed hashes, never as email addresses.
 */
@Component
public class ReputationCounters {

    private static final String DEVICE_FAILURES = "rep:device-failures:";
    private static final String DEVICE_ACCOUNTS = "rep:device-accounts:";
    private static final String NETWORK_FAILURES = "rep:ip-failures:";
    private static final String NETWORK_ACCOUNTS = "rep:ip-accounts:";
    private static final String ACCOUNT_FAILURES = "rep:account-failures:";

    private final StringRedisTemplate redis;

    public ReputationCounters(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public ReputationSignals read(UUID deviceId, Duration deviceAge, boolean recentlyReidentified,
                                  String ipAddress, String accountKey) {
        return new ReputationSignals(
                deviceAge,
                recentlyReidentified,
                count(DEVICE_FAILURES + deviceId),
                size(DEVICE_ACCOUNTS + deviceId),
                count(NETWORK_FAILURES + ipAddress),
                size(NETWORK_ACCOUNTS + ipAddress),
                count(ACCOUNT_FAILURES + accountKey));
    }

    public void recordAttempt(UUID deviceId, String ipAddress, String accountKey, Duration longWindow) {
        addToSet(DEVICE_ACCOUNTS + deviceId, accountKey, longWindow);
        addToSet(NETWORK_ACCOUNTS + ipAddress, accountKey, longWindow);
    }

    public void recordFailure(UUID deviceId, String ipAddress, String accountKey, Duration shortWindow) {
        increment(DEVICE_FAILURES + deviceId, shortWindow);
        increment(NETWORK_FAILURES + ipAddress, shortWindow);
        increment(ACCOUNT_FAILURES + accountKey, shortWindow);
    }

    public void recordSuccess(UUID deviceId, String accountKey) {
        redis.delete(DEVICE_FAILURES + deviceId);
        redis.delete(ACCOUNT_FAILURES + accountKey);
    }

    private long count(String key) {
        String value = redis.opsForValue().get(key);
        return value == null ? 0 : Long.parseLong(value);
    }

    private long size(String key) {
        Long size = redis.opsForSet().size(key);
        return size == null ? 0 : size;
    }

    private void increment(String key, Duration window) {
        Long value = redis.opsForValue().increment(key);
        if (value != null && value == 1L) {
            redis.expire(key, window);
        }
    }

    private void addToSet(String key, String member, Duration window) {
        redis.opsForSet().add(key, member);
        redis.expire(key, window);
    }
}
