package com.fabiomartins.accountguard.device.application;

import com.fabiomartins.accountguard.device.domain.ReputationPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.security.SecureRandom;
import java.time.Clock;

@Configuration
public class ReputationConfig {

    @Bean
    public ReputationPolicy reputationPolicy(ReputationProperties properties) {
        return new ReputationPolicy(properties.rules(), new SecureRandom());
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
