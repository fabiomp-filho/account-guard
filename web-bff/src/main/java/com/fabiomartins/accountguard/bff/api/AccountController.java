package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.api.dto.KnownDeviceResponse;
import com.fabiomartins.accountguard.bff.api.dto.LoginActivityResponse;
import com.fabiomartins.accountguard.bff.application.AccountActivityService;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.AccessTokenProvider;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionDeviceStore;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bff")
public class AccountController {

    private final AccountActivityService activityService;
    private final AccessTokenProvider accessTokenProvider;
    private final SessionDeviceStore sessionDeviceStore;

    public AccountController(AccountActivityService activityService,
                             AccessTokenProvider accessTokenProvider,
                             SessionDeviceStore sessionDeviceStore) {
        this.activityService = activityService;
        this.accessTokenProvider = accessTokenProvider;
        this.sessionDeviceStore = sessionDeviceStore;
    }

    /** Current user, or 401 when there is no session. The web app calls this on start. */
    @GetMapping("/session")
    public UserProfile session(HttpSession session) {
        return activityService.profile(accessTokenProvider.accessToken(session));
    }

    @GetMapping("/logins")
    public List<LoginActivityResponse> recentLogins(HttpSession session,
                                                    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        UUID currentDevice = sessionDeviceStore.find(session).orElse(null);
        return activityService.recentLogins(accessTokenProvider.accessToken(session), limit).stream()
                .map(login -> LoginActivityResponse.from(login, currentDevice))
                .toList();
    }

    @GetMapping("/devices")
    public List<KnownDeviceResponse> devices(HttpSession session) {
        UUID currentDevice = sessionDeviceStore.find(session).orElse(null);
        return activityService.devices(accessTokenProvider.accessToken(session)).stream()
                .map(device -> KnownDeviceResponse.from(device, currentDevice))
                .toList();
    }
}
