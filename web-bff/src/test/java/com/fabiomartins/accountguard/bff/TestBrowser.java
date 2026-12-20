package com.fabiomartins.accountguard.bff;

import com.fabiomartins.accountguard.bff.infrastructure.web.EdgeHeaders;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Behaves like the web app in a browser: keeps cookies between requests, sends the
 * CSRF token from its cookie in the header on state-changing requests, and always sends
 * a CAPTCHA token on sign-in (the backend decides whether it must be valid).
 */
final class TestBrowser {

    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0";
    private static final String LOGIN_PATH = "/bff/auth/login";
    private static final String CAPTCHA_TOKEN = "widget-token";

    private final RestClient client;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private final List<String> lastSetCookieHeaders = new ArrayList<>();

    TestBrowser(int port) {
        this.client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {
                    // the test inspects every status itself
                })
                .build();
    }

    ResponseEntity<String> get(String path) {
        return exchange(HttpMethod.GET, path, null);
    }

    ResponseEntity<String> post(String path, String json) {
        if (!cookies.containsKey(EdgeHeaders.CSRF_COOKIE)) {
            get("/bff/session");
        }
        return exchange(HttpMethod.POST, path, json);
    }

    String cookie(String name) {
        return cookies.get(name);
    }

    void forget(String cookieName) {
        cookies.remove(cookieName);
    }

    List<String> lastSetCookieHeaders() {
        return List.copyOf(lastSetCookieHeaders);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json) {
        RestClient.RequestBodySpec request = client.method(method).uri(path)
                .header(HttpHeaders.USER_AGENT, BROWSER_USER_AGENT);
        if (!cookies.isEmpty()) {
            request.header(HttpHeaders.COOKIE, cookies.entrySet().stream()
                    .map(cookie -> cookie.getKey() + "=" + cookie.getValue())
                    .collect(Collectors.joining("; ")));
        }
        if (method != HttpMethod.GET && cookies.containsKey(EdgeHeaders.CSRF_COOKIE)) {
            request.header(EdgeHeaders.CSRF_HEADER, cookies.get(EdgeHeaders.CSRF_COOKIE));
        }
        if (LOGIN_PATH.equals(path)) {
            request.header(EdgeHeaders.CAPTCHA_TOKEN, CAPTCHA_TOKEN);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(json);
        }
        ResponseEntity<String> response = request.retrieve().toEntity(String.class);
        remember(response.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE));
        return response;
    }

    private void remember(List<String> setCookieHeaders) {
        lastSetCookieHeaders.clear();
        lastSetCookieHeaders.addAll(setCookieHeaders);
        for (String header : setCookieHeaders) {
            HttpCookie cookie = parse(header);
            boolean deleted = header.contains("Max-Age=0") || cookie.getValue().isEmpty();
            if (deleted) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie.getValue());
            }
        }
    }

    private static HttpCookie parse(String setCookieHeader) {
        String nameValue = setCookieHeader.split(";", 2)[0];
        int separator = nameValue.indexOf('=');
        return ResponseCookie.from(nameValue.substring(0, separator), nameValue.substring(separator + 1)).build();
    }
}
