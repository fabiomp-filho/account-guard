package com.fabiomartins.accountguard.bff.infrastructure.session;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Remembers which device signed in, so the activity page can mark "this browser"
 * without exposing the device id to scripts.
 */
@Component
public class SessionDeviceStore {

    private static final String DEVICE_ATTRIBUTE = SessionDeviceStore.class.getName() + ".DEVICE";

    public Optional<UUID> find(HttpSession session) {
        return Optional.ofNullable((UUID) session.getAttribute(DEVICE_ATTRIBUTE));
    }

    public void save(HttpSession session, UUID deviceId) {
        session.setAttribute(DEVICE_ATTRIBUTE, deviceId);
    }
}
