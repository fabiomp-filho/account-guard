package com.fabiomartins.accountguard.bff.infrastructure.session;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SessionTokenStore {

    private static final String TOKENS_ATTRIBUTE = SessionTokenStore.class.getName() + ".TOKENS";

    public Optional<TokenSession> find(HttpSession session) {
        return Optional.ofNullable((TokenSession) session.getAttribute(TOKENS_ATTRIBUTE));
    }

    public void save(HttpSession session, TokenSession tokens) {
        session.setAttribute(TOKENS_ATTRIBUTE, tokens);
    }
}
