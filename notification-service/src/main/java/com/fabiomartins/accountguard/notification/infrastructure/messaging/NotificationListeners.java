package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import com.fabiomartins.accountguard.notification.application.NewSignInAlert;
import com.fabiomartins.accountguard.notification.application.NotificationService;
import com.fabiomartins.accountguard.notification.application.PasswordChangedNotice;
import com.fabiomartins.accountguard.notification.application.PasswordResetEmail;
import com.fabiomartins.accountguard.notification.application.VerificationCodeEmail;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListeners {

    private static final String VERIFICATION_CODE_TYPE = "spring.json.value.default.type="
            + "com.fabiomartins.accountguard.notification.infrastructure.messaging.VerificationCodeRequestedEvent";
    private static final String LOGIN_FLAGGED_TYPE = "spring.json.value.default.type="
            + "com.fabiomartins.accountguard.notification.infrastructure.messaging.LoginFlaggedEvent";
    private static final String PASSWORD_RESET_TYPE = "spring.json.value.default.type="
            + "com.fabiomartins.accountguard.notification.infrastructure.messaging.PasswordResetRequestedEvent";
    private static final String PASSWORD_CHANGED_TYPE = "spring.json.value.default.type="
            + "com.fabiomartins.accountguard.notification.infrastructure.messaging.PasswordChangedEvent";

    private final NotificationService notificationService;

    public NotificationListeners(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = "${account-guard.kafka.verification-code-topic}", properties = VERIFICATION_CODE_TYPE)
    public void onVerificationCodeRequested(VerificationCodeRequestedEvent event) {
        notificationService.sendVerificationCode(
                new VerificationCodeEmail(event.email(), event.displayName(), event.code(), event.expiresAt()));
    }

    @KafkaListener(topics = "${account-guard.kafka.login-flagged-topic}", properties = LOGIN_FLAGGED_TYPE)
    public void onLoginFlagged(LoginFlaggedEvent event) {
        notificationService.sendNewSignInAlert(
                new NewSignInAlert(event.email(), event.ipAddress(), event.userAgent(), event.occurredAt()));
    }

    @KafkaListener(topics = "${account-guard.kafka.password-reset-requested-topic}", properties = PASSWORD_RESET_TYPE)
    public void onPasswordResetRequested(PasswordResetRequestedEvent event) {
        notificationService.sendPasswordReset(
                new PasswordResetEmail(event.email(), event.displayName(), event.resetToken(), event.expiresAt()));
    }

    @KafkaListener(topics = "${account-guard.kafka.password-changed-topic}", properties = PASSWORD_CHANGED_TYPE)
    public void onPasswordChanged(PasswordChangedEvent event) {
        notificationService.sendPasswordChanged(
                new PasswordChangedNotice(event.email(), event.displayName(), event.occurredAt()));
    }
}
