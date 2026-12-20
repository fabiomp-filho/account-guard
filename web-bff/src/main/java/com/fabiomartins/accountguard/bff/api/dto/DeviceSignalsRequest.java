package com.fabiomartins.accountguard.bff.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Browser signals collected by the web app. device-service keeps only hashes of them.
 */
public record DeviceSignalsRequest(@NotNull @Size(max = 16) Map<String, @Size(max = 512) String> signals) {
}
