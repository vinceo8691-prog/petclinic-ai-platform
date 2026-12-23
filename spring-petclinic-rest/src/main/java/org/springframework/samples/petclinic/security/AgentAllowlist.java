package org.springframework.samples.petclinic.security;

import java.util.Set;

/**
 * Every operation the agent may ever perform, as "METHOD /path" with the path inside the application (no context
 * path). A request must be on this list and in its grant. Adding an entry is a reviewed code change with its own
 * tests.
 */
record AgentAllowlist(Set<String> operations) {

    /** Release 1 allows nothing. Release 2 adds {@code GET /api/agent-tools/owner-lookup}. */
    static final AgentAllowlist RELEASE_ONE = new AgentAllowlist(Set.of());
}
