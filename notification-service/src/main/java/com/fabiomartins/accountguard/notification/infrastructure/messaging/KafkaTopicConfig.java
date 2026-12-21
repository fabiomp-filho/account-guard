package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declared here too, so the listeners find their topics at startup even if this service
 * starts before the producers.
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;

    @Bean
    public NewTopic verificationCodeTopic(@Value("${account-guard.kafka.verification-code-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    public NewTopic loginFlaggedTopic(@Value("${account-guard.kafka.login-flagged-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    public NewTopic passwordResetRequestedTopic(
            @Value("${account-guard.kafka.password-reset-requested-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    public NewTopic passwordChangedTopic(@Value("${account-guard.kafka.password-changed-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }
}
