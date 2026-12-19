package com.fabiomartins.accountguard.bff.infrastructure.client;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;

/**
 * A downstream service answered with an error. Status, body and selected headers are
 * kept so the BFF can pass the same answer to the browser.
 */
public class DownstreamException extends RuntimeException {

    private final HttpStatusCode status;
    private final byte[] body;
    private final HttpHeaders headers;

    public DownstreamException(HttpStatusCode status, byte[] body, HttpHeaders headers) {
        super("Downstream service answered " + status);
        this.status = status;
        this.body = body.clone();
        this.headers = headers;
    }

    public HttpStatusCode getStatus() {
        return status;
    }

    public byte[] getBody() {
        return body.clone();
    }

    public HttpHeaders getHeaders() {
        return headers;
    }
}
