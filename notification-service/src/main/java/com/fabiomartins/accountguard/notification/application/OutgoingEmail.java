package com.fabiomartins.accountguard.notification.application;

public record OutgoingEmail(String to, String subject, String body) {
}
