package com.fabiomartins.accountguard.bff.infrastructure.session;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.AuthTokens;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Returns a usable access token for the session, refreshing it shortly before it expires.
 *
 * <p>Refresh tokens are single-use, so two parallel requests of the same session must not
 * both refresh. Requests of one session share a lock (striped, so memory stays bounded) and
 * re-read the session after acquiring it. {@link ReentrantLock} is used instead of
 * {@code synchronized} so virtual threads are not pinned while waiting on the HTTP call.
 * The lock is per BFF instance: with several instances, sticky sessions keep it effective.
 */
@Component
public class AccessTokenProvider {

    private static final Duration REFRESH_MARGIN = Duration.ofSeconds(30);
    private static final int LOCK_STRIPES = 64;

    private final SessionTokenStore tokenStore;
    private final AuthServiceClient authServiceClient;
    private final Clock clock;
    private final ReentrantLock[] locks = new ReentrantLock[LOCK_STRIPES];

    public AccessTokenProvider(SessionTokenStore tokenStore, AuthServiceClient authServiceClient, Clock clock) {
        this.tokenStore = tokenStore;
        this.authServiceClient = authServiceClient;
        this.clock = clock;
        for (int stripe = 0; stripe < LOCK_STRIPES; stripe++) {
            locks[stripe] = new ReentrantLock();
        }
    }

    public String accessToken(HttpSession session) {
        TokenSession tokens = tokenStore.find(session).orElseThrow(SessionExpiredException::new);
        if (!tokens.expiresWithin(REFRESH_MARGIN, clock.instant())) {
            return tokens.accessToken();
        }

        ReentrantLock lock = lockFor(session.getId());
        lock.lock();
        try {
            TokenSession current = tokenStore.find(session).orElseThrow(SessionExpiredException::new);
            Instant now = clock.instant();
            if (!current.expiresWithin(REFRESH_MARGIN, now)) {
                return current.accessToken();
            }
            TokenSession refreshed = TokenSession.from(refresh(current.refreshToken()), now);
            tokenStore.save(session, refreshed);
            return refreshed.accessToken();
        } finally {
            lock.unlock();
        }
    }

    private AuthTokens refresh(String refreshToken) {
        try {
            return authServiceClient.refresh(refreshToken);
        } catch (DownstreamException refreshRejected) {
            throw new SessionExpiredException();
        }
    }

    private ReentrantLock lockFor(String sessionId) {
        return locks[Math.floorMod(sessionId.hashCode(), LOCK_STRIPES)];
    }
}
