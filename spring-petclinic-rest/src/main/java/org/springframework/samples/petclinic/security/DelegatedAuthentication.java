package org.springframework.samples.petclinic.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * "Employee X acting through the agent": the employee's roles as recorded in the grant, so method security applies
 * unchanged, but a principal type of its own, so the agent-origin ceiling can cap it.
 */
class DelegatedAuthentication extends AbstractAuthenticationToken {

    private final transient DelegationGrant grant;

    DelegatedAuthentication(DelegationGrant grant) {
        super(grant.employeeRoles().stream().map(SimpleGrantedAuthority::new).toList());
        this.grant = grant;
        setAuthenticated(true);
    }

    DelegationGrant grant() {
        return grant;
    }

    @Override
    public String getName() {
        return grant.employeeSubject();
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return grant.employeeSubject();
    }
}
