package org.springframework.samples.petclinic.security;

import java.util.Set;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Replaces the Cognito key source with a local test key, keeping the real validators, so tests can sign their own
 * tokens. Shared by every test that sends a bearer token; one key per test run.
 */
@TestConfiguration
class TestJwtConfiguration {

    static final TestTokens TOKENS = new TestTokens();

    @Bean
    @Primary
    JwtDecoder testJwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(TOKENS.publicKey()).build();
        decoder.setJwtValidator(TokenValidators.accessToken(TestTokens.ISSUER, Set.of(TestTokens.SPA_CLIENT, TestTokens.AGENT_CLIENT)));
        return decoder;
    }
}
