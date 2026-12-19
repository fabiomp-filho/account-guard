package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.AccountTemporarilyLockedException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidCredentialsException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidRefreshTokenException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.LoginEventPublisher;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.LoginSucceededEvent;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import com.fabiomartins.accountguard.auth.infrastructure.redis.LoginAttemptLimiter;
import com.fabiomartins.accountguard.auth.infrastructure.redis.RefreshTokenStore;
import com.fabiomartins.accountguard.auth.infrastructure.security.AccessTokenIssuer;
import com.fabiomartins.accountguard.auth.infrastructure.security.TokenProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenStore refreshTokenStore;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final LoginEventPublisher loginEventPublisher;
    private final TokenProperties tokenProperties;
    private final Clock clock;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AccessTokenIssuer accessTokenIssuer,
                       RefreshTokenStore refreshTokenStore,
                       LoginAttemptLimiter loginAttemptLimiter,
                       LoginEventPublisher loginEventPublisher,
                       TokenProperties tokenProperties,
                       Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenStore = refreshTokenStore;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.loginEventPublisher = loginEventPublisher;
        this.tokenProperties = tokenProperties;
        this.clock = clock;
    }

    public AuthTokens login(LoginCommand command) {
        String email = User.normalizeEmail(command.email());
        loginAttemptLimiter.lockRemaining(email).ifPresent(remaining -> {
            throw new AccountTemporarilyLockedException(remaining);
        });

        Optional<User> user = userRepository.findByEmail(email)
                .filter(candidate -> passwordEncoder.matches(command.password(), candidate.getPasswordHash()));
        if (user.isEmpty()) {
            loginAttemptLimiter.registerFailure(email);
            throw new InvalidCredentialsException();
        }

        loginAttemptLimiter.reset(email);
        loginEventPublisher.publish(toEvent(user.get(), command));
        return issueTokens(user.get());
    }

    public AuthTokens refresh(String refreshToken) {
        UUID userId = refreshTokenStore.consume(refreshToken)
                .orElseThrow(InvalidRefreshTokenException::new);
        User user = userRepository.findById(userId)
                .orElseThrow(InvalidRefreshTokenException::new);
        return issueTokens(user);
    }

    public void logout(String refreshToken) {
        refreshTokenStore.revoke(refreshToken);
    }

    private AuthTokens issueTokens(User user) {
        return new AuthTokens(
                accessTokenIssuer.issue(user),
                refreshTokenStore.create(user.getId()),
                tokenProperties.accessTokenTtl().toSeconds());
    }

    private LoginSucceededEvent toEvent(User user, LoginCommand command) {
        return new LoginSucceededEvent(
                UUID.randomUUID(),
                user.getId(),
                user.getEmail(),
                command.deviceId(),
                command.ipAddress(),
                command.userAgent(),
                clock.instant());
    }
}
