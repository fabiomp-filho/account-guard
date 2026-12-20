package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import com.fabiomartins.accountguard.bff.infrastructure.client.LoginChallenge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Talks to device-service with safe fallbacks: if it is unavailable, users can still
 * sign in, but every attempt is treated as unknown and must pass a CAPTCHA.
 */
@Service
public class DeviceGuard {

    private static final Logger log = LoggerFactory.getLogger(DeviceGuard.class);

    private final DeviceServiceClient deviceServiceClient;

    public DeviceGuard(DeviceServiceClient deviceServiceClient) {
        this.deviceServiceClient = deviceServiceClient;
    }

    public Optional<DeviceIdentity> identify(String token, String ipAddress, Map<String, String> signals) {
        try {
            return Optional.ofNullable(deviceServiceClient.identify(token, ipAddress, signals));
        } catch (RestClientException | DownstreamException unavailable) {
            log.warn("Device identification unavailable: {}", unavailable.getMessage());
            return Optional.empty();
        }
    }

    public LoginChallenge assess(Optional<DeviceIdentity> device, String ipAddress, String email) {
        if (device.isEmpty()) {
            return LoginChallenge.CAPTCHA;
        }
        try {
            return deviceServiceClient.assess(device.get().deviceId(), ipAddress, email);
        } catch (RestClientException | DownstreamException unavailable) {
            log.warn("Login assessment unavailable: {}", unavailable.getMessage());
            return LoginChallenge.CAPTCHA;
        }
    }

    public void recordOutcome(Optional<DeviceIdentity> device, String ipAddress, String email, boolean success) {
        device.map(DeviceIdentity::deviceId).ifPresent(deviceId -> record(deviceId, ipAddress, email, success));
    }

    private void record(UUID deviceId, String ipAddress, String email, boolean success) {
        try {
            deviceServiceClient.recordOutcome(deviceId, ipAddress, email, success);
        } catch (RestClientException | DownstreamException unavailable) {
            log.warn("Login outcome not recorded: {}", unavailable.getMessage());
        }
    }
}
