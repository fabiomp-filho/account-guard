package com.fabiomartins.accountguard.auth.infrastructure.redis;

import com.fabiomartins.accountguard.auth.infrastructure.security.TokenProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Opaque refresh tokens kept in Redis with a TTL.
 * Tokens are single-use: {@link #consume(String)} removes the token atomically (rotation).
 * Each user's tokens are also listed in a set, so all of them can be revoked at once.
 */
@Component
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh-token:";
    private static final String USER_TOKENS_PREFIX = "user-refresh-tokens:";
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
        redis.opsForSet().add(userTokensKey(userId), token);
        redis.expire(userTokensKey(userId), properties.refreshTokenTtl());
        return token;
    }

    public Optional<UUID> consume(String token) {
        Optional<UUID> userId = Optional.ofNullable(redis.opsForValue().getAndDelete(KEY_PREFIX + token))
                .map(UUID::fromString);
        userId.ifPresent(owner -> redis.opsForSet().remove(userTokensKey(owner), token));
        return userId;
    }

    public void revoke(String token) {
        consume(token);
    }

    /** Signs the user out of every device: no refresh token of theirs works any more. */
    public void revokeAll(UUID userId) {
        Set<String> tokens = redis.opsForSet().members(userTokensKey(userId));
        if (tokens != null && !tokens.isEmpty()) {
            redis.delete(tokens.stream().map(token -> KEY_PREFIX + token).toList());
        }
        redis.delete(userTokensKey(userId));
    }

    private static String userTokensKey(UUID userId) {
        return USER_TOKENS_PREFIX + userId;
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
