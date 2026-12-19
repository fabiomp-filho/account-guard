package com.fabiomartins.accountguard.auth.infrastructure.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.util.UUID;

/**
 * Signing key for access tokens (RS256).
 *
 * <p>The key pair is generated at startup to keep local setup at zero steps.
 * In production it would be loaded from a secret store, and the JWKS endpoint
 * would expose both the current and the previous key during rotation.
 */
@Configuration
public class JwtKeyConfig {

    private static final int KEY_SIZE = 2048;

    @Bean
    public RSAKey signingKey() throws JOSEException {
        return new RSAKeyGenerator(KEY_SIZE)
                .keyID(UUID.randomUUID().toString())
                .generate();
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAKey signingKey) throws JOSEException {
        return NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
    }
}
