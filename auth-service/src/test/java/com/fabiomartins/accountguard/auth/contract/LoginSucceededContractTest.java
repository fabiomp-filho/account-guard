package com.fabiomartins.accountguard.auth.contract;

import com.fabiomartins.accountguard.auth.infrastructure.messaging.EventJson;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.LoginSucceededEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/** auth-service publishes exactly the shape its consumers test against. */
class LoginSucceededContractTest {

    private static final String TOPIC = "auth.login-succeeded";

    @Test
    void publishedEventMatchesContract() throws IOException {
        LoginSucceededEvent event = EventJson.mapper()
                .readValue(EventContract.bytes(TOPIC), LoginSucceededEvent.class);

        try (JsonSerializer<LoginSucceededEvent> serializer = EventJson.<LoginSucceededEvent>serializer()) {
            assertThat(EventContract.tree(serializer.serialize(TOPIC, event))).isEqualTo(EventContract.tree(TOPIC));
        }
    }
}
