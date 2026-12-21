package com.fabiomartins.accountguard.bff.infrastructure.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the single-page app for its client-side routes, so a page reload on
 * {@code /login} returns the app instead of a 404.
 */
@Controller
public class SpaForwardController {

    private static final String SPA_ENTRY_POINT = "forward:/index.html";

    @GetMapping({"/", "/login", "/register", "/forgot-password", "/reset-password"})
    public String spa() {
        return SPA_ENTRY_POINT;
    }
}
