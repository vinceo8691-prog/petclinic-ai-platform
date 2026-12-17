package org.springframework.samples.petclinic.security;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

/** The agent's own machine identity: authenticated, with no authorities at all. On its own it may do nothing. */
class AgentIdentityAuthentication extends AbstractAuthenticationToken {

    private final transient Jwt jwt;

    AgentIdentityAuthentication(Jwt jwt) {
        super(List.of());
        this.jwt = jwt;
        setAuthenticated(true);
    }

    String clientId() {
        return jwt.getClaimAsString("client_id");
    }

    @Override
    public String getName() {
        return "agent " + clientId();
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return clientId();
    }
}
