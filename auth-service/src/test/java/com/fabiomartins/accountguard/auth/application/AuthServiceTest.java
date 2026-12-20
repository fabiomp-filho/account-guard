package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.InvalidCredentialsException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidRefreshTokenException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.LoginEventPublisher;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.LoginSucceededEvent;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import com.fabiomartins.accountguard.auth.infrastructure.redis.LoginThrottle;
import com.fabiomartins.accountguard.auth.infrastructure.redis.RefreshTokenStore;
import com.fabiomartins.accountguard.auth.infrastructure.security.AccessTokenIssuer;
import com.fabiomartins.accountguard.auth.infrastructure.security.TokenProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String EMAIL = "jane@example.com";
    private static final String PASSWORD = "s3cret-password";
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AccessTokenIssuer accessTokenIssuer;
    @Mock
    private RefreshTokenStore refreshTokenStore;
    @Mock
    private LoginThrottle loginThrottle;
    @Mock
    private LoginEventPublisher loginEventPublisher;

    private AuthService authService;
    private User user;

    @BeforeEach
    void setUp() {
        TokenProperties tokenProperties = new TokenProperties("test-issuer", Duration.ofMinutes(15), Duration.ofDays(7));
        authService = new AuthService(userRepository, passwordEncoder, accessTokenIssuer, refreshTokenStore,
                loginThrottle, loginEventPublisher, tokenProperties, Clock.fixed(NOW, ZoneOffset.UTC));
        user = User.register(EMAIL, "hashed", "Jane");
    }

    @Test
    void loginIssuesTokensAndPublishesEvent() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(accessTokenIssuer.issue(user)).thenReturn("access-token");
        when(refreshTokenStore.create(user.getId())).thenReturn("refresh-token");

        AuthTokens tokens = authService.login(loginCommand(" Jane@Example.com "));

        assertThat(tokens).isEqualTo(new AuthTokens("access-token", "refresh-token", 900));
        verify(loginThrottle).reset(EMAIL);

        ArgumentCaptor<LoginSucceededEvent> event = ArgumentCaptor.forClass(LoginSucceededEvent.class);
        verify(loginEventPublisher).publish(event.capture());
        assertThat(event.getValue().userId()).isEqualTo(user.getId());
        assertThat(event.getValue().deviceId()).isEqualTo("device-1");
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
    }

    @Test
    void loginWithWrongPasswordRegistersFailure() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(loginCommand(EMAIL)))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(loginThrottle).registerFailure(EMAIL);
        verify(loginEventPublisher, never()).publish(any());
    }

    @Test
    void unknownEmailIsCheckedAgainstPlaceholderHashAndFailsLikeWrongPassword() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(loginCommand(EMAIL)))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordEncoder).matches(eq(PASSWORD), any());
        verify(loginThrottle).registerFailure(EMAIL);
    }

    @Test
    void everyLoginGoesThroughThrottleFirst() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(loginCommand(EMAIL)));

        InOrder order = inOrder(loginThrottle, userRepository);
        order.verify(loginThrottle).pause(EMAIL);
        order.verify(userRepository).findByEmail(EMAIL);
    }

    @Test
    void refreshWithUnknownTokenFails() {
        when(refreshTokenStore.consume("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh("unknown"))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshRotatesToken() {
        UUID userId = user.getId();
        when(refreshTokenStore.consume("old-token")).thenReturn(Optional.of(userId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(accessTokenIssuer.issue(user)).thenReturn("new-access");
        when(refreshTokenStore.create(userId)).thenReturn("new-refresh");

        AuthTokens tokens = authService.refresh("old-token");

        assertThat(tokens.refreshToken()).isEqualTo("new-refresh");
    }

    private static LoginCommand loginCommand(String email) {
        return new LoginCommand(email, PASSWORD, "device-1", "203.0.113.10", "JUnit");
    }
}
