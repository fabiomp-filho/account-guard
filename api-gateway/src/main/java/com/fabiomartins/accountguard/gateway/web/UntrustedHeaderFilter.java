package com.fabiomartins.accountguard.gateway.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;

/**
 * Removes headers that only trusted infrastructure may set, before anything reads them.
 *
 * <ul>
 *   <li>Trace context ({@value EdgeHeaders#TRACEPARENT}, {@value EdgeHeaders#TRACESTATE},
 *       {@value EdgeHeaders#BAGGAGE}): clients cannot choose the trace id.</li>
 *   <li>{@value EdgeHeaders#FORWARDED} and {@code X-Forwarded-*}: clients cannot fake their IP.
 *       The gateway then sets {@value EdgeHeaders#X_FORWARDED_FOR} from the TCP connection only,
 *       so the risk analysis downstream always sees the real client address.</li>
 * </ul>
 *
 * <p>Runs first, before the HTTP observation filter, so tracing never sees the removed headers.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UntrustedHeaderFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(new SanitizedRequest(request), response);
    }

    static boolean isUntrusted(String headerName) {
        String name = headerName.toLowerCase(Locale.ROOT);
        return EdgeHeaders.UNTRUSTED_TRACE_HEADERS.contains(name)
                || name.equals(EdgeHeaders.FORWARDED.toLowerCase(Locale.ROOT))
                || name.startsWith(EdgeHeaders.X_FORWARDED_PREFIX.toLowerCase(Locale.ROOT));
    }

    private static final class SanitizedRequest extends HttpServletRequestWrapper {

        SanitizedRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            return isUntrusted(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return isUntrusted(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            return Collections.enumeration(Collections.list(super.getHeaderNames()).stream()
                    .filter(name -> !isUntrusted(name))
                    .toList());
        }
    }
}
