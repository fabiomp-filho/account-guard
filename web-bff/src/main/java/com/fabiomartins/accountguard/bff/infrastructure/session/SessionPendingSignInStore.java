package com.fabiomartins.accountguard.bff.infrastructure.session;

import com.fabiomartins.accountguard.bff.application.PendingSignIn;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SessionPendingSignInStore {

    private static final String PENDING_ATTRIBUTE = SessionPendingSignInStore.class.getName() + ".PENDING";

    public Optional<PendingSignIn> find(HttpSession session) {
        return Optional.ofNullable((PendingSignIn) session.getAttribute(PENDING_ATTRIBUTE));
    }

    public void save(HttpSession session, PendingSignIn pending) {
        session.setAttribute(PENDING_ATTRIBUTE, pending);
    }

    public void remove(HttpSession session) {
        session.removeAttribute(PENDING_ATTRIBUTE);
    }
}
