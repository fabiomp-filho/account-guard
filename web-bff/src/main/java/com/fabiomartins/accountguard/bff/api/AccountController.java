package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.api.dto.ChangePasswordRequest;
import com.fabiomartins.accountguard.bff.api.dto.KnownDeviceResponse;
import com.fabiomartins.accountguard.bff.api.dto.LoginActivityResponse;
import com.fabiomartins.accountguard.bff.application.AccountActivityService;
import com.fabiomartins.accountguard.bff.application.AccountSecurityService;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.AccessTokenProvider;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionAuthenticator;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionDeviceStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bff")
public class AccountController {

    private final AccountActivityService activityService;
    private final AccountSecurityService securityService;
    private final AccessTokenProvider accessTokenProvider;
    private final SessionDeviceStore sessionDeviceStore;
    private final SessionAuthenticator sessionAuthenticator;

    public AccountController(AccountActivityService activityService,
                             AccountSecurityService securityService,
                             AccessTokenProvider accessTokenProvider,
                             SessionDeviceStore sessionDeviceStore,
                             SessionAuthenticator sessionAuthenticator) {
        this.activityService = activityService;
        this.securityService = securityService;
        this.accessTokenProvider = accessTokenProvider;
        this.sessionDeviceStore = sessionDeviceStore;
        this.sessionAuthenticator = sessionAuthenticator;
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

    /**
     * Changing the password signs out every device, this one included: the user signs in
     * again with the new password, which also proves they know it.
     */
    @PostMapping("/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest httpRequest) {
        securityService.changePassword(accessTokenProvider.accessToken(httpRequest.getSession()),
                request.currentPassword(), request.newPassword());
        sessionAuthenticator.signOut(httpRequest);
    }

    @PostMapping("/account/sign-out-everywhere")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signOutEverywhere(HttpServletRequest httpRequest) {
        securityService.signOutEverywhere(accessTokenProvider.accessToken(httpRequest.getSession()));
        sessionAuthenticator.signOut(httpRequest);
    }
}
