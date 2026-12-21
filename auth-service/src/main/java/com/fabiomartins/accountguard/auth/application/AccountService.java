package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.InvalidCurrentPasswordException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidResetTokenException;
import com.fabiomartins.accountguard.auth.application.exception.UserNotFoundException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.AccountEventPublisher;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.PasswordChangedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.PasswordResetRequestedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.SessionsRevokedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import com.fabiomartins.accountguard.auth.infrastructure.redis.LoginThrottle;
import com.fabiomartins.accountguard.auth.infrastructure.redis.PasswordResetProperties;
import com.fabiomartins.accountguard.auth.infrastructure.redis.PasswordResetStore;
import com.fabiomartins.accountguard.auth.infrastructure.redis.RefreshTokenStore;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Account security actions. Every action that changes how the account is accessed ends
 * all existing sign-ins: refresh tokens are revoked here, and web-bff ends browser
 * sessions when it receives {@code account.sessions-revoked}.
 */
@Service
public class AccountService {

    static final String REASON_PASSWORD_CHANGED = "PASSWORD_CHANGED";
    static final String REASON_SIGN_OUT_EVERYWHERE = "SIGN_OUT_EVERYWHERE";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenStore refreshTokenStore;
    private final PasswordResetStore passwordResetStore;
    private final PasswordResetProperties resetProperties;
    private final LoginThrottle loginThrottle;
    private final AccountEventPublisher eventPublisher;
    private final Clock clock;

    public AccountService(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          RefreshTokenStore refreshTokenStore,
                          PasswordResetStore passwordResetStore,
                          PasswordResetProperties resetProperties,
                          LoginThrottle loginThrottle,
                          AccountEventPublisher eventPublisher,
                          Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenStore = refreshTokenStore;
        this.passwordResetStore = passwordResetStore;
        this.resetProperties = resetProperties;
        this.loginThrottle = loginThrottle;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Requires the current password, so a stolen session alone cannot take over the
     * account. Wrong attempts go through the same throttle as sign-in.
     */
    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        loginThrottle.pause(user.getEmail());
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            loginThrottle.registerFailure(user.getEmail());
            throw new InvalidCurrentPasswordException();
        }
        loginThrottle.reset(user.getEmail());
        applyNewPassword(user, newPassword);
    }

    public void signOutEverywhere(UUID userId) {
        refreshTokenStore.revokeAll(userId);
        eventPublisher.sessionsRevoked(new SessionsRevokedEvent(
                UUID.randomUUID(), userId, REASON_SIGN_OUT_EVERYWHERE, clock.instant()));
    }

    /**
     * Sends a reset link if the email has an account. The caller always gets the same
     * answer, and repeated requests within the cooldown send nothing, so this cannot be
     * used to find accounts or to flood someone's inbox.
     */
    public void requestPasswordReset(String email) {
        String normalizedEmail = User.normalizeEmail(email);
        Optional<User> user = userRepository.findByEmail(normalizedEmail);
        if (user.isEmpty() || !passwordResetStore.acquireCooldown(normalizedEmail)) {
            return;
        }
        String token = passwordResetStore.create(user.get().getId());
        eventPublisher.passwordResetRequested(new PasswordResetRequestedEvent(
                UUID.randomUUID(), user.get().getEmail(), user.get().getDisplayName(), token,
                clock.instant().plus(resetProperties.tokenTtl())));
    }

    @Transactional
    public void resetPassword(String resetToken, String newPassword) {
        UUID userId = passwordResetStore.consume(resetToken).orElseThrow(InvalidResetTokenException::new);
        User user = userRepository.findById(userId).orElseThrow(InvalidResetTokenException::new);
        applyNewPassword(user, newPassword);
    }

    private void applyNewPassword(User user, String newPassword) {
        user.changePassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        refreshTokenStore.revokeAll(user.getId());
        eventPublisher.passwordChanged(new PasswordChangedEvent(
                UUID.randomUUID(), user.getId(), user.getEmail(), user.getDisplayName(), clock.instant()));
        eventPublisher.sessionsRevoked(new SessionsRevokedEvent(
                UUID.randomUUID(), user.getId(), REASON_PASSWORD_CHANGED, clock.instant()));
    }
}
