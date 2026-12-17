package org.springframework.samples.petclinic.security;

import java.time.Instant;
import java.util.Set;

/**
 * A short-lived, backend-controlled permission for one agent to act, read-only, for one employee (ADR-0007
 * amendment 9). The handle that proves it is never stored, only its hash. Grants are created by B-085.
 *
 * @param id                a public identifier for audit and revocation (not a secret)
 * @param handleHash        SHA-256 of the secret handle, as lower-case hex
 * @param employeeSubject   the Cognito subject of the employee who created the grant
 * @param employeeRoles     the employee's roles when the grant was created, for example ROLE_OWNER_ADMIN
 * @param agentClientId     the only agent app client allowed to present this grant
 * @param allowedOperations the operations the agent may perform under it, as "METHOD /path"
 * @param expiresAt         the grant is unusable from this instant
 * @param revokedAt         when it was revoked, or null
 */
public record DelegationGrant(
    String id,
    String handleHash,
    String employeeSubject,
    Set<String> employeeRoles,
    String agentClientId,
    Set<String> allowedOperations,
    Instant expiresAt,
    Instant revokedAt) {

    boolean activeAt(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    /** Leaves out the hash, so a grant that ends up in a debug log reveals nothing about the handle. */
    @Override
    public String toString() {
        return "DelegationGrant[id=" + id + ", employeeSubject=" + employeeSubject + ", expiresAt=" + expiresAt + "]";
    }
}
