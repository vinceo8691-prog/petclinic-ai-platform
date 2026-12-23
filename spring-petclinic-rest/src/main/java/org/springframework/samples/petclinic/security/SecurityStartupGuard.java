package org.springframework.samples.petclinic.security;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Fail closed (B-086, ADR-0009 section 4): unless the {@code local} profile is active, the application refuses to
 * start when security is disabled or its authentication settings are missing or invalid. It applies to every other
 * profile set, not only a {@code deployed} one, so a deployment that forgets its profile is still protected.
 * <p>
 * A failed guard stops startup, so the readiness probe never reports ready. It deliberately does not call the key
 * source: an unreachable issuer rejects tokens at run time and must not stop the service or take it out of rotation.
 */
@Component
class SecurityStartupGuard implements InitializingBean {

    static final String LOCAL_PROFILE = "local";
    static final String DEPLOYED_PROFILE = "deployed";

    private final Environment environment;

    SecurityStartupGuard(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        List<String> problems = problems(environment);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start: " + String.join("; ", problems)
                + ". For local development only, activate the 'local' profile (for example h2,local).");
        }
    }

    static List<String> problems(Environment environment) {
        List<String> problems = new ArrayList<>();
        if (environment.acceptsProfiles(Profiles.of(LOCAL_PROFILE))) {
            if (environment.acceptsProfiles(Profiles.of(DEPLOYED_PROFILE))) {
                problems.add("the 'local' and 'deployed' profiles cannot both be active");
            }
            return problems;
        }
        // Only the exact value "true" counts, matching the condition that activates JwtAuthenticationConfig.
        if (!"true".equalsIgnoreCase(environment.getProperty("petclinic.security.enable", "true"))) {
            problems.add("petclinic.security.enable is not true");
        }
        String issuer = environment.getProperty("petclinic.security.issuer-uri", "");
        if (issuer.isBlank()) {
            problems.add("petclinic.security.issuer-uri is missing");
        } else if (!isHttpsUrl(issuer)) {
            problems.add("petclinic.security.issuer-uri must be an https URL");
        }
        if (environment.getProperty("petclinic.security.spa-client-id", "").isBlank()) {
            problems.add("petclinic.security.spa-client-id is missing");
        }
        // The same client for both would turn every employee into the agent, or the agent into an employee.
        String agentClientId = environment.getProperty("petclinic.security.agent-client-id", "");
        if (!agentClientId.isBlank()
            && agentClientId.equals(environment.getProperty("petclinic.security.spa-client-id"))) {
            problems.add("petclinic.security.agent-client-id must differ from the spa-client-id");
        }
        return problems;
    }

    private static boolean isHttpsUrl(String value) {
        try {
            URI uri = new URI(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}
