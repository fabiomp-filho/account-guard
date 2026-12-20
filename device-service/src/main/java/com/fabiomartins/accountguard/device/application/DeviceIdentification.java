package com.fabiomartins.accountguard.device.application;

import java.util.UUID;

/**
 * @param token signed token for the cookie; equal to the presented one when nothing changed
 */
public record DeviceIdentification(UUID deviceId, String token) {
}
