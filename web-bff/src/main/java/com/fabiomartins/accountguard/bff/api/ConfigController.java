package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.infrastructure.client.CaptchaProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public runtime settings for the web app, so one build runs in every environment.
 */
@RestController
public class ConfigController {

    private final CaptchaProperties captchaProperties;

    public ConfigController(CaptchaProperties captchaProperties) {
        this.captchaProperties = captchaProperties;
    }

    @GetMapping("/bff/config")
    public WebAppConfig config() {
        return new WebAppConfig(captchaProperties.siteKey());
    }

    public record WebAppConfig(String captchaSiteKey) {
    }
}
