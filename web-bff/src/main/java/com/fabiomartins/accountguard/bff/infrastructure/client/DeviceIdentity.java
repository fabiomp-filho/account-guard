package com.fabiomartins.accountguard.bff.infrastructure.client;

import java.util.UUID;

/**
 * @param token signed token for the device cookie
 */
public record DeviceIdentity(UUID deviceId, String token) {
}
