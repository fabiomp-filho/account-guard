package com.fabiomartins.accountguard.auth.infrastructure.redis;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Counts failed logins per email in a fixed window.
 * The counter expires on its own, so a locked account unlocks without any job.
 */
@Component
public class LoginAttemptLimiter {

    private static final String KEY_PREFIX = "login-failures:";

    private final StringRedisTemplate redis;
    private final LoginProtectionProperties properties;

    public LoginAttemptLimiter(StringRedisTemplate redis, LoginProtectionProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    /**
     * @return how long the account stays locked, or empty when login is allowed
     */
    public Optional<Duration> lockRemaining(String email) {
        String failures = redis.opsForValue().get(key(email));
        if (failures == null || Integer.parseInt(failures) < properties.maxFailedAttempts()) {
            return Optional.empty();
        }
        Long ttlSeconds = redis.getExpire(key(email));
        long remaining = ttlSeconds == null || ttlSeconds < 0 ? properties.lockDuration().toSeconds() : ttlSeconds;
        return Optional.of(Duration.ofSeconds(remaining));
    }

    public void registerFailure(String email) {
        Long failures = redis.opsForValue().increment(key(email));
        if (failures != null && failures == 1L) {
            redis.expire(key(email), properties.lockDuration());
        }
    }

    public void reset(String email) {
        redis.delete(key(email));
    }

    private static String key(String email) {
        return KEY_PREFIX + email;
    }
}
