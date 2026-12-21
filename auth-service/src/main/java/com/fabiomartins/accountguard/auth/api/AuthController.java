package com.fabiomartins.accountguard.auth.api;

import com.fabiomartins.accountguard.auth.api.dto.LoginRequest;
import com.fabiomartins.accountguard.auth.api.dto.PasswordResetConfirmation;
import com.fabiomartins.accountguard.auth.api.dto.PasswordResetRequest;
import com.fabiomartins.accountguard.auth.api.dto.RefreshTokenRequest;
import com.fabiomartins.accountguard.auth.api.dto.RegisterRequest;
import com.fabiomartins.accountguard.auth.api.dto.TokenResponse;
import com.fabiomartins.accountguard.auth.application.AccountService;
import com.fabiomartins.accountguard.auth.application.AuthService;
import com.fabiomartins.accountguard.auth.application.LoginCommand;
import com.fabiomartins.accountguard.auth.application.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final AccountService accountService;

    public AuthController(AuthService authService, UserService userService, AccountService accountService) {
        this.authService = authService;
        this.userService = userService;
        this.accountService = accountService;
    }

    /** Always 202 with no body, whether or not the email was already registered. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request.toCommand());
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        LoginCommand command = new LoginCommand(
                request.email(),
                request.password(),
                request.deviceId(),
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));
        return TokenResponse.from(authService.login(command));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return TokenResponse.from(authService.refresh(request.refreshToken()));
    }

    /** Always 202 with no body, whether or not the email has an account. */
    @PostMapping("/password-resets")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        accountService.requestPasswordReset(request.email());
    }

    @PostMapping("/password-resets/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody PasswordResetConfirmation request) {
        accountService.resetPassword(request.token(), request.newPassword());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }
}
