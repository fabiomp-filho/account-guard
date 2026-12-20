package com.fabiomartins.accountguard.bff.infrastructure.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;

/**
 * Long-lived, HttpOnly cookie holding the signed device token issued by device-service.
 * The BFF only carries it; it cannot read the id without device-service, nor forge one.
 */
@Component
public class DeviceCookie {

    private static final String ROOT_PATH = "/";
    private static final String SAME_SITE_STRICT = "Strict";

    private final DeviceCookieProperties properties;

    public DeviceCookie(DeviceCookieProperties properties) {
        this.properties = properties;
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> properties.name().equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst();
    }

    /** Writes the token when it is new or was renewed. */
    public void writeIfChanged(HttpServletRequest request, HttpServletResponse response, String token) {
        if (token == null || read(request).filter(token::equals).isPresent()) {
            return;
        }
        ResponseCookie cookie = ResponseCookie.from(properties.name(), token)
                .httpOnly(true)
                .secure(properties.secure())
                .sameSite(SAME_SITE_STRICT)
                .path(ROOT_PATH)
                .maxAge(properties.maxAge())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
