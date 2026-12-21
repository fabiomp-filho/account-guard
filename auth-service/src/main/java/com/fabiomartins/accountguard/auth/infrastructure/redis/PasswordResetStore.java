package com.fabiomartins.accountguard.auth.infrastructure.redis;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Single-use password reset tokens. Only a SHA-256 hash of the token is stored, so a
 * Redis dump does not contain working reset links. The token itself has 256 bits of
 * entropy, which is what makes an unsalted hash safe here.
 */
@Component
public class PasswordResetStore {

    private static final String TOKEN_KEY_PREFIX = "password-reset:";
    private static final String COOLDOWN_KEY_PREFIX = "password-reset-cooldown:";
    private static final String COOLDOWN_MARKER = "1";
    private static final int TOKEN_BYTES = 32;
    private static final String HASH_ALGORITHM = "SHA-256";

    private final StringRedisTemplate redis;
    private final PasswordResetProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetStore(StringRedisTemplate redis, PasswordResetProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public String create(UUID userId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(TOKEN_KEY_PREFIX + hash(token), userId.toString(), properties.tokenTtl());
        return token;
    }

    public Optional<UUID> consume(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(redis.opsForValue().getAndDelete(TOKEN_KEY_PREFIX + hash(token)))
                .map(UUID::fromString);
    }

    /** @return {@code false} when a reset email for this address was sent too recently */
    public boolean acquireCooldown(String email) {
        Boolean acquired = redis.opsForValue()
                .setIfAbsent(COOLDOWN_KEY_PREFIX + hash(email), COOLDOWN_MARKER, properties.cooldown());
        return Boolean.TRUE.equals(acquired);
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance(HASH_ALGORITHM).digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is always available", impossible);
        }
    }
}
