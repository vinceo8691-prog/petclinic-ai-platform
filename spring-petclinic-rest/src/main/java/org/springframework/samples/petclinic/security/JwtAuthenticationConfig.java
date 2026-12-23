package org.springframework.samples.petclinic.security;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.Optional;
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
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * Authentication (B-005, B-018, ADR-0009): the API is an OAuth 2 resource server that validates Cognito access
 * tokens. An employee's groups map to the three roles. The agent's machine token carries no authority; with a grant
 * handle it acts for an employee under the agent-origin ceiling (ADR-0007 decision 6). Active unless
 * {@code petclinic.security.enable=false}; there is no other way in (no HTTP Basic, no passwords of our own).
 * Failures are answered through {@link SecurityFailureHandler} (ADR-0008).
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
    AgentAllowlist agentAllowlist() {
        return AgentAllowlist.RELEASE_ONE;
    }

    @Bean
    AgentOriginAuthorizationManager agentOriginAuthorizationManager(AgentAllowlist allowlist) {
        return new AgentOriginAuthorizationManager(allowlist);
    }

    /** No grant can be created yet, so none is ever found and every handle is unusable. B-085 replaces this. */
    @Bean
    GrantStore grantStore() {
        return handleHash -> Optional.empty();
    }

    @Bean
    SecurityFailureHandler securityFailureHandler(JsonMapper jsonMapper, AgentOriginAuthorizationManager ceiling) {
        return new SecurityFailureHandler(jsonMapper, ceiling);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityFailureHandler failureHandler,
                                    AgentOriginAuthorizationManager agentCeiling, GrantStore grantStore,
                                    JwtSecurityProperties properties) throws Exception {
        // @formatter:off
        http
            // CSRF protects browser sessions that send a cookie automatically. This API is stateless and reads
            // credentials only from request headers that a browser never attaches on its own, so there is no
            // ambient credential to forge a request with.
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                // Everything else passes the agent-origin ceiling, then method security by role.
                .anyRequest().access(agentCeiling))
            .addFilterAfter(new AgentGrantFilter(grantStore, failureHandler, Clock.systemUTC()),
                BearerTokenAuthenticationFilter.class)
            .exceptionHandling(handling -> handling
                .authenticationEntryPoint(failureHandler)
                .accessDeniedHandler(failureHandler))
            .oauth2ResourceServer(server -> server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(new AgentAwareConverter(properties.agentClientId())))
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
        Set<String> acceptedClientIds = new LinkedHashSet<>();
        acceptedClientIds.add(properties.spaClientId());
        if (properties.agentClientId() != null && !properties.agentClientId().isBlank()) {
            acceptedClientIds.add(properties.agentClientId());
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(issuer + "/.well-known/jwks.json").build();
        decoder.setJwtValidator(TokenValidators.accessToken(issuer, acceptedClientIds));
        return decoder;
    }
}
