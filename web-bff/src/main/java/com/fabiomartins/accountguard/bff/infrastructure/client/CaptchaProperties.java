package com.fabiomartins.accountguard.bff.infrastructure.client;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cloudflare Turnstile settings. The defaults are Cloudflare's public test keys,
 * which always pass; real keys come from the environment.
 *
 * @param siteKey   public, sent to the web app
 * @param secretKey private, used only to verify tokens server-side
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.captcha")
public record CaptchaProperties(
        @NotBlank String siteKey,
        @NotBlank String secretKey,
        @NotBlank String verifyUrl
) {
}
