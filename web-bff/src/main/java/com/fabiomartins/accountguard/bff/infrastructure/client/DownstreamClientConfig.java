package com.fabiomartins.accountguard.bff.infrastructure.client;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;

/**
 * The BFF talks to the services over the internal network, not through api-gateway:
 * it is itself the edge for browsers, and calling the gateway would make every web
 * login look like it came from the BFF's own IP address.
 *
 * <p>Clients are built from Spring Boot's {@link RestClient.Builder}, so every call is
 * traced and carries the trace context to the services.
 */
@Configuration
public class DownstreamClientConfig {

    @Bean
    public RestClient authServiceRestClient(RestClient.Builder builder, DownstreamProperties properties) {
        return build(builder, properties.authServiceUri());
    }

    @Bean
    public RestClient riskServiceRestClient(RestClient.Builder builder, DownstreamProperties properties) {
        return build(builder, properties.riskServiceUri());
    }

    @Bean
    public RestClient deviceServiceRestClient(RestClient.Builder builder, DownstreamProperties properties) {
        return build(builder, properties.deviceServiceUri());
    }

    private static RestClient build(RestClient.Builder builder, String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    HttpHeaders passThrough = new HttpHeaders();
                    String retryAfter = response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
                    if (retryAfter != null) {
                        passThrough.set(HttpHeaders.RETRY_AFTER, retryAfter);
                    }
                    throw new DownstreamException(response.getStatusCode(), response.getBody().readAllBytes(), passThrough);
                })
                .build();
    }
}
