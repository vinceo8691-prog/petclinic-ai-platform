package org.springframework.samples.petclinic.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for validating Cognito access tokens. All values are public identifiers, not secrets.
 * <p>
 * {@code petclinic.security.enable} (a different property under the same prefix) switches the whole mode on or off;
 * only the {@code local} profile turns it off (B-086). A blank issuer means no token is ever accepted (fail closed).
 *
 * @param issuerUri     the user pool's issuer, for example
 *                      {@code https://cognito-idp.us-east-1.amazonaws.com/<pool id>}
 * @param spaClientId   the app client of the React application, the employee client
 * @param agentClientId the app client of the agent's machine identity; blank means agent tokens are rejected
 */
@ConfigurationProperties("petclinic.security")
public record JwtSecurityProperties(String issuerUri, String spaClientId, String agentClientId) {
}
