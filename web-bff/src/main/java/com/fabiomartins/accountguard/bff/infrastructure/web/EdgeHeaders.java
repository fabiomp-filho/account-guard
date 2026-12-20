package com.fabiomartins.accountguard.bff.infrastructure.web;

import java.util.Set;

/**
 * Header names handled by the BFF, kept in one place so filters, clients and tests
 * refer to the same constants.
 */
public final class EdgeHeaders {

    public static final String TRACE_ID = "X-Trace-Id";

    public static final String TRACEPARENT = "traceparent";
    public static final String TRACESTATE = "tracestate";
    public static final String BAGGAGE = "baggage";

    public static final String X_FORWARDED_FOR = "X-Forwarded-For";

    public static final String CAPTCHA_TOKEN = "X-Captcha-Token";

    public static final String CSRF_HEADER = "X-XSRF-TOKEN";
    public static final String CSRF_COOKIE = "XSRF-TOKEN";

    /** Trace context sent by browsers is ignored: every external request starts a new trace. */
    public static final Set<String> UNTRUSTED_TRACE_HEADERS = Set.of(TRACEPARENT, TRACESTATE, BAGGAGE);

    private EdgeHeaders() {
    }
}
