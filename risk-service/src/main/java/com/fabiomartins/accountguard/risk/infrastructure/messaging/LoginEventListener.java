package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import com.fabiomartins.accountguard.risk.application.LoginObservation;
import com.fabiomartins.accountguard.risk.application.LoginRiskService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class LoginEventListener {

    private final LoginRiskService loginRiskService;

    public LoginEventListener(LoginRiskService loginRiskService) {
        this.loginRiskService = loginRiskService;
    }

    @KafkaListener(topics = "${account-guard.kafka.login-succeeded-topic}")
    public void onLoginSucceeded(LoginSucceededEvent event) {
        loginRiskService.assess(new LoginObservation(
                event.eventId(),
                event.userId(),
                event.email(),
                event.deviceId(),
                event.ipAddress(),
                event.userAgent(),
                event.occurredAt()));
    }
}
