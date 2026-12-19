package com.fabiomartins.accountguard.auth.api;

import com.fabiomartins.accountguard.auth.api.dto.LoginRequest;
import com.fabiomartins.accountguard.auth.api.dto.RefreshTokenRequest;
import com.fabiomartins.accountguard.auth.api.dto.RegisterRequest;
import com.fabiomartins.accountguard.auth.api.dto.TokenResponse;
import com.fabiomartins.accountguard.auth.api.dto.UserResponse;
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

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(userService.register(request.toCommand()));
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

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }
}
