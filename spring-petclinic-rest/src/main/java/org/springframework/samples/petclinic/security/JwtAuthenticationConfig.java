package org.springframework.samples.petclinic.security;

import java.util.Set;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * Employee authentication (B-005, ADR-0009): the API is an OAuth 2 resource server that validates Cognito access
 * tokens and maps the token's groups to the three roles. Active unless {@code petclinic.security.enable=false}; there is
 * no other way in (no HTTP Basic, no passwords of our own). Failures answer 401 or 403 through
 * {@link SecurityFailureHandler} (ADR-0008).
 */
@Configuration
@EnableMethodSecurity(prePostEnabled = true) // Enable @PreAuthorize method-level security
@EnableConfigurationProperties(JwtSecurityProperties.class)
@ConditionalOnProperty(name = "petclinic.security.enable", havingValue = "true", matchIfMissing = true)
public class JwtAuthenticationConfig {

    // ADMIN's name implies it outranks the resource-scoped admin roles, but hasRole()
    // does exact authority matching with no hierarchy unless one is declared here.
    // This is what makes ROLE_ADMIN alone sufficient for @PreAuthorize checks that
    // require ROLE_OWNER_ADMIN or ROLE_VET_ADMIN. See docs/adr/0006-admin-role-hierarchy.md.
    @Bean
    static RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.fromHierarchy("""
            ROLE_ADMIN > ROLE_OWNER_ADMIN
            ROLE_ADMIN > ROLE_VET_ADMIN
            """);
    }

    @Bean
    SecurityFailureHandler securityFailureHandler(JsonMapper jsonMapper) {
        return new SecurityFailureHandler(jsonMapper);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityFailureHandler failureHandler) throws Exception {
        // @formatter:off
        http
            // CSRF protects browser sessions that send a cookie automatically. This API is stateless and reads
            // the credential only from the Authorization header, which a browser never attaches on its own, so
            // there is no ambient credential to forge a request with.
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(handling -> handling
                .authenticationEntryPoint(failureHandler)
                .accessDeniedHandler(failureHandler))
            .oauth2ResourceServer(server -> server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(new CognitoGroupsConverter()))
                .authenticationEntryPoint(failureHandler)
                .accessDeniedHandler(failureHandler));
        // @formatter:on
        return http.build();
    }

    /**
     * The key set is fetched lazily on the first token, so an unreachable issuer rejects tokens (it never lets one
     * through). With no issuer configured the decoder rejects every token.
     */
    @Bean
    JwtDecoder jwtDecoder(JwtSecurityProperties properties) {
        String issuer = properties.issuerUri();
        if (issuer == null || issuer.isBlank() || properties.spaClientId() == null || properties.spaClientId().isBlank()) {
            return token -> {
                throw new BadJwtException("Authentication is not configured");
            };
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(issuer + "/.well-known/jwks.json").build();
        decoder.setJwtValidator(TokenValidators.accessToken(issuer, Set.of(properties.spaClientId())));
        return decoder;
    }
}
