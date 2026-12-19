package com.fabiomartins.accountguard.risk.api;

import com.fabiomartins.accountguard.risk.api.dto.KnownDeviceResponse;
import com.fabiomartins.accountguard.risk.api.dto.LoginAssessmentResponse;
import com.fabiomartins.accountguard.risk.application.LoginActivityQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Lets a signed-in user review where their account was accessed from.
 */
@RestController
@RequestMapping("/api/v1/me")
public class LoginActivityController {

    private final LoginActivityQueryService queryService;

    public LoginActivityController(LoginActivityQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/logins")
    public List<LoginAssessmentResponse> recentLogins(@AuthenticationPrincipal Jwt jwt,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return queryService.recentLogins(userId(jwt), limit).stream()
                .map(LoginAssessmentResponse::from)
                .toList();
    }

    @GetMapping("/devices")
    public List<KnownDeviceResponse> devices(@AuthenticationPrincipal Jwt jwt) {
        return queryService.devices(userId(jwt)).stream()
                .map(KnownDeviceResponse::from)
                .toList();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
