package com.fabiomartins.accountguard.bff.infrastructure.messaging;

import com.fabiomartins.accountguard.bff.infrastructure.session.UserSessionTerminator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * auth-service has already revoked the refresh tokens; this ends the browser sessions that
 * still hold a valid access token, so other devices are signed out right away instead of
 * when their access token expires.
 */
@Component
public class SessionsRevokedListener {

    private static final String EVENT_TYPE = "spring.json.value.default.type="
            + "com.fabiomartins.accountguard.bff.infrastructure.messaging.SessionsRevokedEvent";

    private final UserSessionTerminator sessionTerminator;

    public SessionsRevokedListener(UserSessionTerminator sessionTerminator) {
        this.sessionTerminator = sessionTerminator;
    }

    @KafkaListener(topics = "${account-guard.kafka.sessions-revoked-topic}", properties = EVENT_TYPE)
    public void onSessionsRevoked(SessionsRevokedEvent event) {
        sessionTerminator.terminateAll(event.userId());
    }
}
