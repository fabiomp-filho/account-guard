package com.fabiomartins.accountguard.bff.infrastructure.web;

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
 * The BFF is an edge: browsers cannot choose the trace id. Runs before the HTTP
 * observation filter so tracing never sees client-sent trace context.
 *
 * <p>Forwarded headers need no handling here: the BFF reads the client address from
 * the TCP connection and never copies incoming headers to downstream calls.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UntrustedTraceHeaderFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(new HttpServletRequestWrapper(request) {

            @Override
            public String getHeader(String name) {
                return isTraceHeader(name) ? null : super.getHeader(name);
            }

            @Override
            public Enumeration<String> getHeaders(String name) {
                return isTraceHeader(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
            }

            @Override
            public Enumeration<String> getHeaderNames() {
                return Collections.enumeration(Collections.list(super.getHeaderNames()).stream()
                        .filter(header -> !isTraceHeader(header))
                        .toList());
            }
        }, response);
    }

    private static boolean isTraceHeader(String name) {
        return EdgeHeaders.UNTRUSTED_TRACE_HEADERS.contains(name.toLowerCase(Locale.ROOT));
    }
}
