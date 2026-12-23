package org.springframework.samples.petclinic.security;

import java.util.Optional;

/**
 * Where grants are looked up. No grant can be created yet, so the only production implementation finds nothing; B-085
 * adds the database table shared by every API task, together with creation and revocation.
 */
public interface GrantStore {

    /** A failure to read the store must be thrown, never turned into "found": the request is then refused with 503. */
    Optional<DelegationGrant> findByHandleHash(String handleHash);
}
