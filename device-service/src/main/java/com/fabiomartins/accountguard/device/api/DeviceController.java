package com.fabiomartins.accountguard.device.api;

import com.fabiomartins.accountguard.device.api.dto.AssessmentRequest;
import com.fabiomartins.accountguard.device.api.dto.AssessmentResponse;
import com.fabiomartins.accountguard.device.api.dto.IdentifyRequest;
import com.fabiomartins.accountguard.device.api.dto.IdentifyResponse;
import com.fabiomartins.accountguard.device.api.dto.OutcomeRequest;
import com.fabiomartins.accountguard.device.application.DeviceIdentification;
import com.fabiomartins.accountguard.device.application.DeviceIdentificationService;
import com.fabiomartins.accountguard.device.application.LoginReputationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal API, called only by the edges (web-bff). Not routed by api-gateway.
 */
@RestController
@RequestMapping("/internal/v1")
public class DeviceController {

    private final DeviceIdentificationService identificationService;
    private final LoginReputationService reputationService;

    public DeviceController(DeviceIdentificationService identificationService,
                            LoginReputationService reputationService) {
        this.identificationService = identificationService;
        this.reputationService = reputationService;
    }

    @PostMapping("/devices/identify")
    public IdentifyResponse identify(@Valid @RequestBody IdentifyRequest request) {
        DeviceIdentification identification =
                identificationService.identify(request.token(), request.ipAddress(), request.signals());
        return new IdentifyResponse(identification.deviceId(), identification.token());
    }

    @PostMapping("/login-assessments")
    public AssessmentResponse assess(@Valid @RequestBody AssessmentRequest request) {
        return new AssessmentResponse(reputationService.assess(request.deviceId(), request.ipAddress(), request.email()));
    }

    @PostMapping("/login-outcomes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recordOutcome(@Valid @RequestBody OutcomeRequest request) {
        reputationService.recordOutcome(request.deviceId(), request.ipAddress(), request.email(), request.success());
    }
}
