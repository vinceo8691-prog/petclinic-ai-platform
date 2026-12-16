package org.springframework.samples.petclinic.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer.FrameOptionsConfig;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Permits every request. Only for local development: it needs the {@code local} profile as well as the property, so a
 * property alone cannot turn security off (B-086): {@code SecurityStartupGuard} refuses to start in that case.
 */
@Configuration
@ConditionalOnProperty(name = "petclinic.security.enable", havingValue = "false")
@Profile(SecurityStartupGuard.LOCAL_PROFILE)
public class DisableSecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        // @formatter:off
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests((authz) -> authz
                .anyRequest().permitAll()
            )
            .headers((headers) -> headers
                .frameOptions(FrameOptionsConfig::sameOrigin)  // to avoid setting of X-Frame-Options=deny header
            );
        // @formatter:on
        return http.build();
    }
}
