package com.fabiomartins.accountguard.auth.infrastructure.redis;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Slows down repeated failed logins for an email instead of locking the account.
 *
 * <ul>
 *   <li>No lockout: the owner can always sign in with the right password, so nobody can
 *       lock someone else out by failing on purpose.</li>
 *   <li>Nothing observable to tune against: the response is the same generic error,
 *       there is no Retry-After, and the delay grows with random jitter, so the
 *       thresholds cannot be measured exactly.</li>
 * </ul>
 *
 * <p>Sleeping is cheap here because requests run on virtual threads.
 */
@Component
public class LoginThrottle {

    private static final String KEY_PREFIX = "login-failures:";

    private final StringRedisTemplate redis;
    private final LoginProtectionProperties properties;

    public LoginThrottle(StringRedisTemplate redis, LoginProtectionProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    /** Waits before the credentials of this email are checked. */
    public void pause(String email) {
        Duration delay = delayFor(failures(email));
        if (delay.isZero()) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    public void registerFailure(String email) {
        Long failures = redis.opsForValue().increment(key(email));
        if (failures != null && failures == 1L) {
            redis.expire(key(email), properties.window());
        }
    }

    public void reset(String email) {
        redis.delete(key(email));
    }

    /**
     * @param failures failed attempts before the current one; once {@code freeAttempts}
     *                 have failed, every further attempt waits
     */
    Duration delayFor(long failures) {
        long throttledAttempts = failures - properties.freeAttempts() + 1;
        if (throttledAttempts <= 0) {
            return Duration.ZERO;
        }
        long exponent = Math.min(throttledAttempts - 1, 16);
        Duration exponential = properties.baseDelay().multipliedBy(1L << exponent);
        Duration capped = exponential.compareTo(properties.maxDelay()) > 0 ? properties.maxDelay() : exponential;
        long jitterMillis = ThreadLocalRandom.current().nextLong(properties.maxJitter().toMillis() + 1);
        return capped.plusMillis(jitterMillis);
    }

    private long failures(String email) {
        String value = redis.opsForValue().get(key(email));
        return value == null ? 0 : Long.parseLong(value);
    }

    private static String key(String email) {
        return KEY_PREFIX + email;
    }
}
