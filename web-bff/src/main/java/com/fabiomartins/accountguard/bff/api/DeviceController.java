package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.api.dto.DeviceSignalsRequest;
import com.fabiomartins.accountguard.bff.application.DeviceGuard;
import com.fabiomartins.accountguard.bff.infrastructure.web.DeviceCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Called by the web app when it starts: identifies the browser and sets the device cookie.
 * The response has no body, so the device id never reaches scripts.
 */
@RestController
public class DeviceController {

    private final DeviceGuard deviceGuard;
    private final DeviceCookie deviceCookie;

    public DeviceController(DeviceGuard deviceGuard, DeviceCookie deviceCookie) {
        this.deviceGuard = deviceGuard;
        this.deviceCookie = deviceCookie;
    }

    @PostMapping("/bff/device")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void identify(@Valid @RequestBody DeviceSignalsRequest request,
                         HttpServletRequest httpRequest,
                         HttpServletResponse httpResponse) {
        deviceGuard.identify(deviceCookie.read(httpRequest).orElse(null), httpRequest.getRemoteAddr(), request.signals())
                .ifPresent(device -> deviceCookie.writeIfChanged(httpRequest, httpResponse, device.token()));
    }
}
