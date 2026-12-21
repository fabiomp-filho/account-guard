package com.fabiomartins.accountguard.notification.application;

import com.fabiomartins.accountguard.notification.infrastructure.mail.EmailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final EmailComposer composer;
    private final EmailSender sender;

    public NotificationService(EmailComposer composer, EmailSender sender) {
        this.composer = composer;
        this.sender = sender;
    }

    public void sendVerificationCode(VerificationCodeEmail request) {
        sender.send(composer.verificationCode(request));
    }

    public void sendPasswordReset(PasswordResetEmail request) {
        sender.send(composer.passwordReset(request));
    }

    public void sendPasswordChanged(PasswordChangedNotice notice) {
        sender.send(composer.passwordChanged(notice));
    }

    public void sendNewSignInAlert(NewSignInAlert alert) {
        sender.send(composer.newSignIn(alert));
    }
}
