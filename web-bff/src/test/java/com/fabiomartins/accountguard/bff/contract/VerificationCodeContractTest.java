package com.fabiomartins.accountguard.bff.contract;

import com.fabiomartins.accountguard.bff.infrastructure.messaging.EventJson;
import com.fabiomartins.accountguard.bff.infrastructure.messaging.VerificationCodeRequestedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationCodeContractTest {

    private static final String TOPIC = "notification.verification-code-requested";

    @Test
    void publishedEventMatchesContract() throws IOException {
        VerificationCodeRequestedEvent event = EventJson.mapper()
                .readValue(EventContract.bytes(TOPIC), VerificationCodeRequestedEvent.class);

        try (JsonSerializer<VerificationCodeRequestedEvent> serializer =
                     EventJson.<VerificationCodeRequestedEvent>serializer()) {
            assertThat(EventContract.tree(serializer.serialize(TOPIC, event))).isEqualTo(EventContract.tree(TOPIC));
        }
    }
}
