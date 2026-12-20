package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import org.springframework.boot.autoconfigure.kafka.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;

/**
 * Makes Spring Boot's producer use {@link EventJson}, keeping its KafkaTemplate (and
 * therefore tracing) while fixing the message format.
 */
@Configuration
public class KafkaEventSerializationConfig {

    @Bean
    @SuppressWarnings("unchecked")
    public DefaultKafkaProducerFactoryCustomizer eventJsonSerializer() {
        return factory -> ((DefaultKafkaProducerFactory<Object, Object>) factory).setValueSerializer(EventJson.serializer());
    }
}
