package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.api.dto.LoginRequest;
import com.fabiomartins.accountguard.bff.api.dto.PasswordResetConfirmation;
import com.fabiomartins.accountguard.bff.api.dto.PasswordResetRequest;
import com.fabiomartins.accountguard.bff.api.dto.RegisterRequest;
import com.fabiomartins.accountguard.bff.api.dto.VerificationRequiredResponse;
import com.fabiomartins.accountguard.bff.api.dto.VerifyCodeRequest;
import com.fabiomartins.accountguard.bff.application.AccountSecurityService;
import com.fabiomartins.accountguard.bff.application.InvalidVerificationCodeException;
import com.fabiomartins.accountguard.bff.application.LoginCommand;
import com.fabiomartins.accountguard.bff.application.LoginRejectedException;
import com.fabiomartins.accountguard.bff.application.LoginResult;
import com.fabiomartins.accountguard.bff.application.PendingSignIn;
import com.fabiomartins.accountguard.bff.application.SignInService;
import com.fabiomartins.accountguard.bff.application.SignedInUser;
import com.fabiomartins.accountguard.bff.application.VerificationResult;
import com.fabiomartins.accountguard.bff.infrastructure.client.DeviceIdentity;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionAuthenticator;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionPendingSignInStore;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionTokenStore;
import com.fabiomartins.accountguard.bff.infrastructure.web.DeviceCookie;
import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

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
    private final SessionPendingSignInStore pendingStore;
    private final DeviceCookie deviceCookie;
    private final AccountSecurityService securityService;

    public AuthController(SignInService signInService,
                          SessionAuthenticator sessionAuthenticator,
                          SessionTokenStore tokenStore,
                          SessionPendingSignInStore pendingStore,
                          DeviceCookie deviceCookie,
                          AccountSecurityService securityService) {
        this.signInService = signInService;
        this.sessionAuthenticator = sessionAuthenticator;
        this.tokenStore = tokenStore;
        this.pendingStore = pendingStore;
        this.deviceCookie = deviceCookie;
        this.securityService = securityService;
    }

    /** Same answer whether or not the email already had an account. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@Valid @RequestBody RegisterRequest request) {
        signInService.register(request.email(), request.password(), request.displayName());
    }

    /**
     * 200 with the profile when signed in; 202 when the emailed code is still needed.
     */
    @PostMapping("/login")
    public ResponseEntity<Object> login(@Valid @RequestBody LoginRequest request,
                                        HttpServletRequest httpRequest,
                                        HttpServletResponse httpResponse) {
        LoginCommand command = new LoginCommand(
                request.email(),
                request.password(),
                deviceCookie.read(httpRequest).orElse(null),
                httpRequest.getHeader(EdgeHeaders.CAPTCHA_TOKEN),
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));

        return switch (signInService.login(command)) {
            case LoginResult.SignedIn signedIn -> {
                completeSignIn(signedIn.user(), httpRequest, httpResponse);
                yield ResponseEntity.ok(signedIn.user().profile());
            }
            case LoginResult.VerificationRequired verification -> {
                PendingSignIn pending = verification.pending();
                pendingStore.save(sessionAuthenticator.newAnonymousSession(httpRequest), pending);
                deviceCookie.writeIfChanged(httpRequest, httpResponse, pending.deviceToken());
                yield ResponseEntity.status(HttpStatus.ACCEPTED).body(VerificationRequiredResponse.required());
            }
        };
    }

    @PostMapping("/verify")
    public UserProfile verify(@Valid @RequestBody VerifyCodeRequest request,
                              HttpServletRequest httpRequest,
                              HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession(false);
        PendingSignIn pending = Optional.ofNullable(session)
                .flatMap(pendingStore::find)
                .orElseThrow(LoginRejectedException::new);

        return switch (signInService.verify(pending, request.code(), httpRequest.getRemoteAddr())) {
            case VerificationResult.Verified verified -> {
                pendingStore.remove(session);
                completeSignIn(verified.user(), httpRequest, httpResponse);
                yield verified.user().profile();
            }
            case VerificationResult.WrongCode wrongCode -> {
                pendingStore.save(session, wrongCode.pending());
                throw new InvalidVerificationCodeException();
            }
            case VerificationResult.Discarded discarded -> {
                pendingStore.remove(session);
                throw new LoginRejectedException();
            }
        };
    }

    private void completeSignIn(SignedInUser user, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        sessionAuthenticator.signIn(httpRequest, httpResponse, user.profile(), user.tokens(),
                user.device().map(DeviceIdentity::deviceId));
        user.device().ifPresent(device -> deviceCookie.writeIfChanged(httpRequest, httpResponse, device.token()));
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

    /** Always 202: the answer does not reveal whether the email has an account. */
    @PostMapping("/password-resets")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        securityService.requestPasswordReset(request.email());
    }

    @PostMapping("/password-resets/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody PasswordResetConfirmation request, HttpServletRequest httpRequest) {
        securityService.resetPassword(request.token(), request.newPassword());
        sessionAuthenticator.signOut(httpRequest);
    }
}
