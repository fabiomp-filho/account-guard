package com.fabiomartins.accountguard.bff.infrastructure.security;

import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * Session-based security for the web app.
 *
 * <ul>
 *   <li>The session cookie is HttpOnly, so scripts cannot read it; tokens never reach the browser.</li>
 *   <li>CSRF: the token is sent in a readable cookie ({@value EdgeHeaders#CSRF_COOKIE}) and must come back
 *       in the {@value EdgeHeaders#CSRF_HEADER} header on every state-changing request, login included.</li>
 *   <li>Content Security Policy only allows the app's own scripts and the CAPTCHA widget.
 *       Inline styles are allowed because Ant Design injects its CSS at runtime.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    private static final String AUTH_ENDPOINTS = "/bff/auth/**";
    private static final String DEVICE_ENDPOINT = "/bff/device";
    private static final String CONFIG_ENDPOINT = "/bff/config";
    private static final String CAPTCHA_ORIGIN = "https://challenges.cloudflare.com";
    private static final String BFF_ENDPOINTS = "/bff/**";
    private static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self' " + CAPTCHA_ORIGIN,
            "frame-src " + CAPTCHA_ORIGIN,
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data:",
            "font-src 'self'",
            "connect-src 'self'",
            "frame-ancestors 'none'",
            "base-uri 'self'",
            "form-action 'self'");

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository securityContextRepository)
            throws Exception {
        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookieName(EdgeHeaders.CSRF_COOKIE);
        csrfTokenRepository.setHeaderName(EdgeHeaders.CSRF_HEADER);

        // Plain (non-masked) token, loaded on every request so the cookie is always present for the app
        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        return http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfRequestHandler))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, AUTH_ENDPOINTS, DEVICE_ENDPOINT).permitAll()
                        .requestMatchers(HttpMethod.GET, CONFIG_ENDPOINT).permitAll()
                        .requestMatchers(BFF_ENDPOINTS).authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
                .build();
    }
}
