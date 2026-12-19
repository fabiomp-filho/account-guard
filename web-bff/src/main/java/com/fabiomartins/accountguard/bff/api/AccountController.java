package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.application.AccountActivityService;
import com.fabiomartins.accountguard.bff.infrastructure.client.KnownDevice;
import com.fabiomartins.accountguard.bff.infrastructure.client.LoginActivity;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.AccessTokenProvider;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/bff")
public class AccountController {

    private final AccountActivityService activityService;
    private final AccessTokenProvider accessTokenProvider;

    public AccountController(AccountActivityService activityService, AccessTokenProvider accessTokenProvider) {
        this.activityService = activityService;
        this.accessTokenProvider = accessTokenProvider;
    }

    /** Current user, or 401 when there is no session. The web app calls this on start. */
    @GetMapping("/session")
    public UserProfile session(HttpSession session) {
        return activityService.profile(accessTokenProvider.accessToken(session));
    }

    @GetMapping("/logins")
    public List<LoginActivity> recentLogins(HttpSession session,
                                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return activityService.recentLogins(accessTokenProvider.accessToken(session), limit);
    }

    @GetMapping("/devices")
    public List<KnownDevice> devices(HttpSession session) {
        return activityService.devices(accessTokenProvider.accessToken(session));
    }
}
