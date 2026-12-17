package org.springframework.samples.petclinic.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Decides what kind of principal a verified token is from the app client it was issued to (set by Cognito, not by the
 * caller). The agent's client gives a machine identity with no authorities, whatever claims the token carries; any
 * other accepted client is an employee, whose roles come from the groups claim.
 */
class AgentAwareConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final String agentClientId;
    private final CognitoGroupsConverter employeeConverter = new CognitoGroupsConverter();

    AgentAwareConverter(String agentClientId) {
        this.agentClientId = agentClientId;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        if (agentClientId != null && !agentClientId.isBlank()
            && agentClientId.equals(jwt.getClaimAsString("client_id"))) {
            return new AgentIdentityAuthentication(jwt);
        }
        return employeeConverter.convert(jwt);
    }
}
