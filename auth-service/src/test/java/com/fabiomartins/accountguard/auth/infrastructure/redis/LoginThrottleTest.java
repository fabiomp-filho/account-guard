package com.fabiomartins.accountguard.auth.infrastructure.redis;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LoginThrottleTest {

    private static final Duration BASE_DELAY = Duration.ofMillis(250);
    private static final Duration MAX_DELAY = Duration.ofSeconds(4);
    private static final Duration MAX_JITTER = Duration.ofMillis(400);

    private final LoginThrottle throttle = new LoginThrottle(mock(StringRedisTemplate.class),
            new LoginProtectionProperties(3, BASE_DELAY, MAX_DELAY, MAX_JITTER, Duration.ofMinutes(15)));

    @Test
    void firstAttemptsAreNotDelayed() {
        assertThat(throttle.delayFor(0)).isZero();
        assertThat(throttle.delayFor(3)).isZero();
    }

    @Test
    void delayGrowsExponentiallyWithJitter() {
        assertThat(throttle.delayFor(4)).isBetween(BASE_DELAY, BASE_DELAY.plus(MAX_JITTER));
        assertThat(throttle.delayFor(6)).isBetween(BASE_DELAY.multipliedBy(4), BASE_DELAY.multipliedBy(4).plus(MAX_JITTER));
    }

    @Test
    void delayIsCapped() {
        assertThat(throttle.delayFor(500)).isBetween(MAX_DELAY, MAX_DELAY.plus(MAX_JITTER));
    }
}
