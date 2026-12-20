package com.fabiomartins.accountguard.device.infrastructure.token;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.Map;

/**
 * @param keys       signing keys by key id; old keys stay listed while their tokens are still in use
 * @param currentKey key id used to sign new tokens
 * @param renewAfter tokens older than this are re-signed (same device id, new date, current key)
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.device-token")
public record DeviceTokenProperties(
        @NotEmpty Map<String, String> keys,
        @NotBlank String currentKey,
        @NotNull Duration renewAfter
) {
}
