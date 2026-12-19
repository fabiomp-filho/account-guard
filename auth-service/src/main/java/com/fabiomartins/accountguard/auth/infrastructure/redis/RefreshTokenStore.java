package com.fabiomartins.accountguard.auth.infrastructure.redis;

import com.fabiomartins.accountguard.auth.infrastructure.security.TokenProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Opaque refresh tokens kept in Redis with a TTL.
 * Tokens are single-use: {@link #consume(String)} removes the token atomically (rotation).
 */
@Component
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh-token:";
    private static final int TOKEN_BYTES = 32;

    private final StringRedisTemplate redis;
    private final TokenProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenStore(StringRedisTemplate redis, TokenProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public String create(UUID userId) {
        String token = generateToken();
        redis.opsForValue().set(KEY_PREFIX + token, userId.toString(), properties.refreshTokenTtl());
        return token;
    }

    public Optional<UUID> consume(String token) {
        return Optional.ofNullable(redis.opsForValue().getAndDelete(KEY_PREFIX + token))
                .map(UUID::fromString);
    }

    public void revoke(String token) {
        redis.delete(KEY_PREFIX + token);
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
