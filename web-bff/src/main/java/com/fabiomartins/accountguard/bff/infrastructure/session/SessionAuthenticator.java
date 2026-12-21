package com.fabiomartins.accountguard.bff.infrastructure.session;

import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Starts and ends the browser session after auth-service accepted the credentials.
 */
@Component
public class SessionAuthenticator {

    private final SecurityContextRepository securityContextRepository;
    private final SessionTokenStore tokenStore;
    private final SessionDeviceStore deviceStore;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public SessionAuthenticator(SecurityContextRepository securityContextRepository,
                                SessionTokenStore tokenStore,
                                SessionDeviceStore deviceStore) {
        this.securityContextRepository = securityContextRepository;
        this.tokenStore = tokenStore;
        this.deviceStore = deviceStore;
    }

    public void signIn(HttpServletRequest request, HttpServletResponse response,
                       UserProfile user, TokenSession tokens, Optional<UUID> deviceId) {
        HttpSession session = renewSession(request);
        tokenStore.save(session, tokens);
        deviceId.ifPresent(id -> deviceStore.save(session, id));
        // Indexes the session by user, so all of a user's sessions can be ended at once
        session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, user.id().toString());

        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user.id().toString(), null, List.of()));
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    public void signOut(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        contextHolder.clearContext();
    }

    /** Session for a sign-in that is not complete yet; it carries no authentication. */
    public HttpSession newAnonymousSession(HttpServletRequest request) {
        return renewSession(request);
    }

    /** A new session id on every sign-in prevents session fixation. */
    private static HttpSession renewSession(HttpServletRequest request) {
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        return request.getSession(true);
    }
}
