package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.InvalidCurrentPasswordException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidResetTokenException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.AccountEventPublisher;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.PasswordResetRequestedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.SessionsRevokedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import com.fabiomartins.accountguard.auth.infrastructure.redis.LoginThrottle;
import com.fabiomartins.accountguard.auth.infrastructure.redis.PasswordResetProperties;
import com.fabiomartins.accountguard.auth.infrastructure.redis.PasswordResetStore;
import com.fabiomartins.accountguard.auth.infrastructure.redis.RefreshTokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T18:00:00Z");
    private static final String EMAIL = "alice@example.com";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenStore refreshTokenStore;
    @Mock
    private PasswordResetStore passwordResetStore;
    @Mock
    private LoginThrottle loginThrottle;
    @Mock
    private AccountEventPublisher eventPublisher;

    private AccountService accountService;
    private User alice;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(userRepository, passwordEncoder, refreshTokenStore, passwordResetStore,
                new PasswordResetProperties(Duration.ofMinutes(30), Duration.ofMinutes(1)),
                loginThrottle, eventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
        alice = User.register(EMAIL, "old-hash", "Alice");
    }

    @Test
    void wrongCurrentPasswordChangesNothingAndCountsAsAFailure() {
        when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(passwordEncoder.matches("guess", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> accountService.changePassword(alice.getId(), "guess", "new-password"))
                .isInstanceOf(InvalidCurrentPasswordException.class);

        verify(loginThrottle).registerFailure(EMAIL);
        verify(refreshTokenStore, never()).revokeAll(any());
        verifyNoInteractions(eventPublisher);
        assertThat(alice.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    void changingThePasswordEndsEverySignIn() {
        when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(passwordEncoder.matches("current", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

        accountService.changePassword(alice.getId(), "current", "new-password");

        assertThat(alice.getPasswordHash()).isEqualTo("new-hash");
        verify(refreshTokenStore).revokeAll(alice.getId());
        verify(eventPublisher).passwordChanged(any());
        ArgumentCaptor<SessionsRevokedEvent> revoked = ArgumentCaptor.forClass(SessionsRevokedEvent.class);
        verify(eventPublisher).sessionsRevoked(revoked.capture());
        assertThat(revoked.getValue().reason()).isEqualTo(AccountService.REASON_PASSWORD_CHANGED);
    }

    @Test
    void resetRequestForUnknownEmailSendsNothing() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        accountService.requestPasswordReset(" Nobody@Example.com ");

        verifyNoInteractions(passwordResetStore, eventPublisher);
    }

    @Test
    void repeatedResetRequestsWithinTheCooldownSendNothing() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(alice));
        when(passwordResetStore.acquireCooldown(EMAIL)).thenReturn(false);

        accountService.requestPasswordReset(EMAIL);

        verify(passwordResetStore, never()).create(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void resetRequestEmailsALinkThatExpires() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(alice));
        when(passwordResetStore.acquireCooldown(EMAIL)).thenReturn(true);
        when(passwordResetStore.create(alice.getId())).thenReturn("reset-token");

        accountService.requestPasswordReset(EMAIL);

        ArgumentCaptor<PasswordResetRequestedEvent> event = ArgumentCaptor.forClass(PasswordResetRequestedEvent.class);
        verify(eventPublisher).passwordResetRequested(event.capture());
        assertThat(event.getValue().resetToken()).isEqualTo("reset-token");
        assertThat(event.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void invalidResetTokenIsRejected() {
        when(passwordResetStore.consume("used-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.resetPassword("used-token", "new-password"))
                .isInstanceOf(InvalidResetTokenException.class);

        verifyNoInteractions(refreshTokenStore, eventPublisher);
    }

    @Test
    void signOutEverywhereRevokesAllTokensAndTellsTheEdges() {
        accountService.signOutEverywhere(alice.getId());

        verify(refreshTokenStore).revokeAll(alice.getId());
        ArgumentCaptor<SessionsRevokedEvent> revoked = ArgumentCaptor.forClass(SessionsRevokedEvent.class);
        verify(eventPublisher).sessionsRevoked(revoked.capture());
        assertThat(revoked.getValue().reason()).isEqualTo(AccountService.REASON_SIGN_OUT_EVERYWHERE);
    }
}
