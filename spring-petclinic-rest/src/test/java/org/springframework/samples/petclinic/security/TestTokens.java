package org.springframework.samples.petclinic.security;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Builds locally signed tokens shaped like Cognito access tokens. Test code only: there is no token-minting facility in
 * main code, and {@link TestSecretsAbsentFromMainTest} checks that.
 */
final class TestTokens {

    /** Matches {@code petclinic.security.issuer-uri} in {@code src/test/resources/application.properties}. */
    static final String ISSUER = "https://issuer.test/pool";
    /** Matches {@code petclinic.security.spa-client-id} in the same file. */
    static final String SPA_CLIENT = "test-spa-client";
    static final String AGENT_CLIENT = "test-agent-client";

    private final KeyPair keyPair;
    private final NimbusJwtEncoder encoder;

    TestTokens() {
        this.keyPair = generateKeyPair();
        this.encoder = encoderFor(keyPair);
    }

    RSAPublicKey publicKey() {
        return (RSAPublicKey) keyPair.getPublic();
    }

    /** A valid employee access token for the given groups; claims in {@code overrides} replace or add to the defaults. */
    String employeeToken(List<String> groups, Map<String, Object> overrides) {
        return sign(encoder, claims(groups, overrides));
    }

    String employeeToken(List<String> groups) {
        return employeeToken(groups, Map.of());
    }

    /** A machine token shaped like a client-credentials token: the client is its subject, with no user or groups. */
    String agentToken() {
        return employeeToken(null, Map.of("sub", AGENT_CLIENT, "client_id", AGENT_CLIENT,
            "scope", "petclinic-api/agent.read"));
    }

    /** Same claims, signed by a different key (an attacker's). */
    String signedByOtherKey(List<String> groups) {
        return sign(encoderFor(generateKeyPair()), claims(groups, Map.of()));
    }

    static String unsigned(String signedToken) {
        String[] parts = signedToken.split("\\.");
        String header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        return header + "." + parts[1] + ".";
    }

    /** Replaces the groups in the payload and keeps the original signature, so the signature no longer matches. */
    static String withTamperedPayload(String signedToken, List<String> newGroups) {
        String[] parts = signedToken.split("\\.");
        String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String tampered = json.replaceFirst("\\[[^\\]]*\\]", "[\"" + String.join("\",\"", newGroups) + "\"]");
        return parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
            .encodeToString(tampered.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
    }

    private static Map<String, Object> claims(List<String> groups, Map<String, Object> overrides) {
        Instant now = Instant.now();
        Map<String, Object> claims = new HashMap<>();
        claims.put("iss", ISSUER);
        claims.put("sub", "employee-subject-1");
        claims.put("client_id", SPA_CLIENT);
        claims.put("token_use", "access");
        claims.put("scope", "openid profile");
        claims.put("iat", now);
        claims.put("exp", now.plusSeconds(300));
        if (groups != null) {
            claims.put("cognito:groups", groups);
        }
        claims.putAll(overrides);
        return claims;
    }

    private static String sign(NimbusJwtEncoder encoder, Map<String, Object> claims) {
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder();
        claims.forEach(builder::claim);
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, builder.build())).getTokenValue();
    }

    private static NimbusJwtEncoder encoderFor(KeyPair pair) {
        RSAKey key = new RSAKey.Builder((RSAPublicKey) pair.getPublic()).privateKey(pair.getPrivate())
            .keyID("test-key").build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
