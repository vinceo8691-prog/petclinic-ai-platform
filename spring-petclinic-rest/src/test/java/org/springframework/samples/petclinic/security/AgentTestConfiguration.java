package org.springframework.samples.petclinic.security;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Test-inserted grants and a test allowlist. Production has neither yet: no grant can be created (B-085) and the
 * allowlist is empty (until Release 2), so the permitted path can only be exercised here.
 */
@TestConfiguration
class AgentTestConfiguration {

    static final String LIST_VETS = "GET /api/vets";
    static final String LIST_OWNERS = "GET /api/owners";
    /** A handle whose lookup fails, standing in for an unreachable grant store. */
    static final String HANDLE_THAT_BREAKS_THE_STORE = "pcg_store-is-down";

    static final InMemoryGrantStore GRANTS = new InMemoryGrantStore();

    static class InMemoryGrantStore implements GrantStore {

        private final Map<String, DelegationGrant> grantsByHash = new ConcurrentHashMap<>();

        @Override
        public Optional<DelegationGrant> findByHandleHash(String handleHash) {
            if (AgentGrantFilter.hash(HANDLE_THAT_BREAKS_THE_STORE).equals(handleHash)) {
                throw new IllegalStateException("store is down");
            }
            return Optional.ofNullable(grantsByHash.get(handleHash));
        }

        /** Stores a grant for the given roles and operations and returns its handle. */
        String insert(Set<String> roles, Set<String> operations, String agentClientId, Instant expiresAt,
                      Instant revokedAt) {
            String handle = AgentGrantFilter.HANDLE_PREFIX + UUID.randomUUID();
            grantsByHash.put(AgentGrantFilter.hash(handle), new DelegationGrant(UUID.randomUUID().toString(),
                AgentGrantFilter.hash(handle), "employee-subject-1", roles, agentClientId, operations, expiresAt,
                revokedAt));
            return handle;
        }

        String insertActive(Set<String> roles, Set<String> operations) {
            return insert(roles, operations, TestTokens.AGENT_CLIENT, Instant.now().plusSeconds(120), null);
        }
    }

    @Bean
    @Primary
    GrantStore testGrantStore() {
        return GRANTS;
    }

    @Bean
    @Primary
    AgentAllowlist testAgentAllowlist() {
        return new AgentAllowlist(Set.of(LIST_VETS, LIST_OWNERS));
    }
}
