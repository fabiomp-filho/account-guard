package com.fabiomartins.accountguard.risk.contract;

import com.fabiomartins.accountguard.risk.domain.RiskReason;
import com.fabiomartins.accountguard.risk.infrastructure.messaging.EventJson;
import com.fabiomartins.accountguard.risk.infrastructure.messaging.LoginFlaggedEvent;
import com.fabiomartins.accountguard.risk.infrastructure.messaging.LoginSucceededEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class EventContractsTest {

    private static final String CONSUMED_TOPIC = "auth.login-succeeded";
    private static final String PUBLISHED_TOPIC = "risk.login-flagged";

    @Test
    void readsLoginSucceededFromAuthService() {
        try (JsonDeserializer<LoginSucceededEvent> deserializer =
                     new JsonDeserializer<>(LoginSucceededEvent.class).ignoreTypeHeaders()) {
            LoginSucceededEvent event = deserializer.deserialize(CONSUMED_TOPIC, EventContract.bytes(CONSUMED_TOPIC));

            assertThat(event.eventId()).isNotNull();
            assertThat(event.userId()).isNotNull();
            assertThat(event.email()).isEqualTo("alice@example.com");
            assertThat(event.deviceId()).isNotBlank();
            assertThat(event.ipAddress()).isEqualTo("201.17.88.140");
            assertThat(event.occurredAt()).isNotNull();
        }
    }

    @Test
    void publishedLoginFlaggedMatchesContract() throws IOException {
        LoginFlaggedEvent event = EventJson.mapper()
                .readValue(EventContract.bytes(PUBLISHED_TOPIC), LoginFlaggedEvent.class);
        assertThat(event.reasons()).containsExactly(RiskReason.NEW_DEVICE);

        try (JsonSerializer<LoginFlaggedEvent> serializer = EventJson.<LoginFlaggedEvent>serializer()) {
            assertThat(EventContract.tree(serializer.serialize(PUBLISHED_TOPIC, event)))
                    .isEqualTo(EventContract.tree(PUBLISHED_TOPIC));
        }
    }
}
