package com.fabiomartins.accountguard.bff.infrastructure.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

/**
 * Ends every browser session of a user, on every BFF instance: sessions live in Redis,
 * indexed by user id (see {@link SessionAuthenticator}).
 */
@Component
public class UserSessionTerminator {

    private static final Logger log = LoggerFactory.getLogger(UserSessionTerminator.class);

    private final FindByIndexNameSessionRepository<? extends Session> sessionRepository;

    public UserSessionTerminator(FindByIndexNameSessionRepository<? extends Session> sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public void terminateAll(UUID userId) {
        Set<String> sessionIds = sessionRepository.findByPrincipalName(userId.toString()).keySet();
        sessionIds.forEach(sessionRepository::deleteById);
        log.info("Ended {} session(s) of user {}", sessionIds.size(), userId);
    }
}
