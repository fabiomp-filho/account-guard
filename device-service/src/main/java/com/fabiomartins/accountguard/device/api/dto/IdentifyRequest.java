package com.fabiomartins.accountguard.device.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * @param token     device token from the cookie, if any
 * @param ipAddress client address as seen by the edge
 * @param signals   browser signals; may be empty
 */
public record IdentifyRequest(
        @Size(max = 256) String token,
        @NotBlank @Size(max = 64) String ipAddress,
        @Size(max = 16) Map<String, String> signals
) {
}
