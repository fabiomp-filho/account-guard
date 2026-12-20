package com.fabiomartins.accountguard.device.api.dto;

import java.util.UUID;

public record IdentifyResponse(UUID deviceId, String token) {
}
