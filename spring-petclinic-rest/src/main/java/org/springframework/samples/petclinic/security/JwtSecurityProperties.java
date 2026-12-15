package org.springframework.samples.petclinic.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for validating Cognito access tokens. Both values are public identifiers, not secrets.
 * <p>
 * {@code petclinic.security.enable} (a different property under the same prefix) still switches the whole mode on or
 * off; B-086 inverts its default. A blank issuer means no token is ever accepted (fail closed).
 *
 * @param issuerUri   the user pool's issuer, for example {@code https://cognito-idp.us-east-1.amazonaws.com/<pool id>}
 * @param spaClientId the app client of the React application; the only client whose tokens are accepted until the
 *                    agent's client is added (B-018)
 */
@ConfigurationProperties("petclinic.security")
public record JwtSecurityProperties(String issuerUri, String spaClientId) {
}
