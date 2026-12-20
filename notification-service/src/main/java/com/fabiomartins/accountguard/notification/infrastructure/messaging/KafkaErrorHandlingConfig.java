package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * A mail server hiccup should not lose a sign-in code: retry with backoff for about a
 * minute, then give up and log. Codes expire quickly, so later delivery is pointless.
 */
@Configuration
public class KafkaErrorHandlingConfig {

    private static final long INITIAL_INTERVAL_MS = 1_000L;
    private static final double MULTIPLIER = 2.0;
    private static final long MAX_ELAPSED_MS = 60_000L;

    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(INITIAL_INTERVAL_MS, MULTIPLIER);
        backOff.setMaxElapsedTime(MAX_ELAPSED_MS);
        return new DefaultErrorHandler(backOff);
    }
}
