package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.kafka.support.serializer.JsonSerializer;

/**
 * JSON format of published events, fixed explicitly instead of relying on library
 * defaults: dates as ISO-8601 text and no Java type headers, so any consumer can read
 * them. The expected shape per topic lives in the repository's {@code contracts} folder.
 */
public final class EventJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private EventJson() {
    }

    public static <T> JsonSerializer<T> serializer() {
        return new JsonSerializer<T>(MAPPER).noTypeInfo();
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }
}
