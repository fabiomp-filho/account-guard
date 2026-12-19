package com.fabiomartins.accountguard.gateway.web;

import java.util.Set;

/**
 * Header names handled at the edge, kept in one place so every filter and test
 * refers to the same constants.
 */
public final class EdgeHeaders {

    public static final String TRACE_ID = "X-Trace-Id";

    public static final String TRACEPARENT = "traceparent";
    public static final String TRACESTATE = "tracestate";
    public static final String BAGGAGE = "baggage";

    public static final String FORWARDED = "Forwarded";
    public static final String X_FORWARDED_FOR = "X-Forwarded-For";
    public static final String X_FORWARDED_PREFIX = "X-Forwarded-";

    /** Trace context sent by clients is ignored: every external request starts a new trace. */
    public static final Set<String> UNTRUSTED_TRACE_HEADERS = Set.of(TRACEPARENT, TRACESTATE, BAGGAGE);

    private EdgeHeaders() {
    }
}
