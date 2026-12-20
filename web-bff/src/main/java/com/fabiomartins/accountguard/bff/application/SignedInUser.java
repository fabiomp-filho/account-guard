package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;

import java.util.Optional;

/**
 * @param device identified device, empty when device-service was unavailable
 */
public record SignedInUser(UserProfile profile, TokenSession tokens, Optional<DeviceIdentity> device) {
}
