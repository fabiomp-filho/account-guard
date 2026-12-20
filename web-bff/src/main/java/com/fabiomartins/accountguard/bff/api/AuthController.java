package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.api.dto.LoginRequest;
import com.fabiomartins.accountguard.bff.api.dto.RegisterRequest;
import com.fabiomartins.accountguard.bff.application.LoginCommand;
import com.fabiomartins.accountguard.bff.application.SignInService;
import com.fabiomartins.accountguard.bff.application.SignedInUser;
import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionAuthenticator;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionTokenStore;
import com.fabiomartins.accountguard.bff.infrastructure.web.DeviceCookie;
import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in endpoints for the web app. Responses carry the user profile only;
 * tokens stay in the server-side session.
 */
@RestController
@RequestMapping("/bff/auth")
public class AuthController {

    private final SignInService signInService;
    private final SessionAuthenticator sessionAuthenticator;
    private final SessionTokenStore tokenStore;
    private final DeviceCookie deviceCookie;

    public AuthController(SignInService signInService,
                          SessionAuthenticator sessionAuthenticator,
                          SessionTokenStore tokenStore,
                          DeviceCookie deviceCookie) {
        this.signInService = signInService;
        this.sessionAuthenticator = sessionAuthenticator;
        this.tokenStore = tokenStore;
        this.deviceCookie = deviceCookie;
    }

    /** Same answer whether or not the email already had an account. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@Valid @RequestBody RegisterRequest request) {
        signInService.register(request.email(), request.password(), request.displayName());
    }

    @PostMapping("/login")
    public UserProfile login(@Valid @RequestBody LoginRequest request,
                             HttpServletRequest httpRequest,
                             HttpServletResponse httpResponse) {
        LoginCommand command = new LoginCommand(
                request.email(),
                request.password(),
                deviceCookie.read(httpRequest).orElse(null),
                httpRequest.getHeader(EdgeHeaders.CAPTCHA_TOKEN),
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));
        SignedInUser user = signInService.login(command);
        sessionAuthenticator.signIn(httpRequest, httpResponse, user.profile(), user.tokens(),
                user.device().map(DeviceIdentity::deviceId));
        user.device().ifPresent(device -> deviceCookie.writeIfChanged(httpRequest, httpResponse, device.token()));
        return user.profile();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            tokenStore.find(session).ifPresent(signInService::logout);
        }
        sessionAuthenticator.signOut(httpRequest);
    }
}
