package org.springframework.samples.petclinic.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Turns "a verified agent machine token" plus "a grant handle" into "employee X acting through the agent". It runs
 * after the bearer-token filter.
 * <ul>
 * <li>No handle: the principal is left as it is.</li>
 * <li>A handle with no bearer token: not authenticated, answered 401 by the authorization step.</li>
 * <li>A handle with an employee token: 403. Only the agent may use a handle.</li>
 * <li>A handle with the agent's token that is empty, repeated, unknown, expired, revoked or issued to another agent:
 *     401, one answer for every cause.</li>
 * <li>The grant store cannot be read: 503. Never access.</li>
 * </ul>
 * Neither the handle nor its hash is ever logged. Not a {@code @Component}: it belongs to the security chain only.
 */
class AgentGrantFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Agent-Grant";
    static final String HANDLE_PREFIX = "pcg_";

    private static final Logger grantLogger = LoggerFactory.getLogger(AgentGrantFilter.class);

    private final GrantStore grantStore;
    private final SecurityFailureHandler failureHandler;
    private final Clock clock;

    AgentGrantFilter(GrantStore grantStore, SecurityFailureHandler failureHandler, Clock clock) {
        this.grantStore = grantStore;
        this.failureHandler = failureHandler;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        List<String> handles = Collections.list(request.getHeaders(HEADER));
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (handles.isEmpty() || current == null || current instanceof AnonymousAuthenticationToken) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!(current instanceof AgentIdentityAuthentication agent)) {
            failureHandler.handle(request, response, new AccessDeniedException("Only the agent may use a grant"));
            return;
        }
        Optional<DelegationGrant> grant;
        try {
            grant = handles.size() == 1 ? resolve(handles.get(0), agent.clientId()) : Optional.empty();
        } catch (RuntimeException storeFailure) {
            grantLogger.error("The grant store could not be read ({})", storeFailure.getClass().getSimpleName());
            failureHandler.unavailable(request, response);
            return;
        }
        if (grant.isEmpty()) {
            failureHandler.commence(request, response, new BadCredentialsException("Unusable grant"));
            return;
        }
        SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
        securityContext.setAuthentication(new DelegatedAuthentication(grant.get()));
        SecurityContextHolder.setContext(securityContext);
        grantLogger.info("Agent {} acting under grant {} at {} {}", agent.clientId(), grant.get().id(),
            request.getMethod(), request.getRequestURI());
        filterChain.doFilter(request, response);
    }

    private Optional<DelegationGrant> resolve(String handle, String presentingAgentClientId) {
        if (!handle.startsWith(HANDLE_PREFIX)) {
            return Optional.empty();
        }
        return grantStore.findByHandleHash(hash(handle))
            .filter(grant -> grant.activeAt(clock.instant()))
            .filter(grant -> grant.agentClientId().equals(presentingAgentClientId));
    }

    static String hash(String handle) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(handle.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
