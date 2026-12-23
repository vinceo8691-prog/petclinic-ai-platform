package org.springframework.samples.petclinic.security;

import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * The agent-origin ceiling (ADR-0007 decision 6): separate from the role hierarchy, and deny-only.
 * <ul>
 * <li>The agent's machine identity without a grant may perform nothing.</li>
 * <li>Under a grant it may perform only an operation that is on the server's allowlist and in the grant, whatever the
 *     employee's roles say. Method security still checks the role afterwards.</li>
 * <li>An authenticated employee passes, and method security decides by role.</li>
 * </ul>
 */
class AgentOriginAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final AgentAllowlist allowlist;

    AgentOriginAuthorizationManager(AgentAllowlist allowlist) {
        this.allowlist = allowlist;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authenticationSupplier,
                                         RequestAuthorizationContext context) {
        Authentication authentication = authenticationSupplier.get();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
            || !authentication.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        return new AuthorizationDecision(permits(authentication, context.getRequest()));
    }

    /** Whether the ceiling lets this principal make this request; says nothing about roles. */
    boolean permits(Authentication authentication, HttpServletRequest request) {
        if (authentication instanceof DelegatedAuthentication delegated) {
            // The path inside the application: the request URI also carries the context path (/petclinic).
            String operation = request.getMethod() + " "
                + request.getRequestURI().substring(request.getContextPath().length());
            return allowlist.operations().contains(operation)
                && delegated.grant().allowedOperations().contains(operation);
        }
        return !(authentication instanceof AgentIdentityAuthentication);
    }
}
