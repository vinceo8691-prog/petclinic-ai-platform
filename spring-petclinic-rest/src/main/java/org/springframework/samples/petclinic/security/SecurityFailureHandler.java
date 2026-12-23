package org.springframework.samples.petclinic.security;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * The one place security failures are turned into responses (ADR-0008): 401 when the caller is not authenticated
 * (missing, malformed, expired or otherwise invalid token or grant handle), 403 when it is authenticated but not
 * permitted, and 503 when a grant cannot be checked. All write the same RFC 7807 body shape as
 * {@code ExceptionControllerAdvice}, with a stable {@code title} and {@code code} that clients can rely on.
 * <p>
 * Two rules matter here. The status is set with {@code setStatus}, never {@code sendError}: {@code sendError} makes
 * the servlet container re-dispatch to {@code /error}, where the request is authorized again and a 401 became a 403
 * (found in the identity spike). And the body and the log never contain the token, the grant handle, the missing
 * role or the reason a credential failed.
 */
class SecurityFailureHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String UNAUTHENTICATED_TITLE = "Unauthenticated";
    static final String UNAUTHENTICATED_CODE = "AUTHENTICATION_REQUIRED";
    static final String UNAUTHENTICATED_DETAIL = "Authentication is required to access this resource";
    static final String FORBIDDEN_TITLE = "Forbidden";
    static final String FORBIDDEN_CODE = "ROLE_NOT_PERMITTED";
    static final String FORBIDDEN_DETAIL = "You do not have permission to access this resource";
    static final String AGENT_FORBIDDEN_CODE = "NOT_PERMITTED_VIA_ASSISTANT";
    static final String AGENT_FORBIDDEN_DETAIL = "This is not permitted via the assistant";
    static final String UNAVAILABLE_TITLE = "Service Unavailable";
    static final String UNAVAILABLE_CODE = "TEMPORARILY_UNAVAILABLE";
    static final String UNAVAILABLE_DETAIL = "The request cannot be authorized right now; try again shortly";
    static final String RETRY_AFTER_SECONDS = "5";
    static final String WWW_AUTHENTICATE_VALUE = "Bearer";

    private static final Logger logger = LoggerFactory.getLogger(SecurityFailureHandler.class);

    private final JsonMapper jsonMapper;
    private final AgentOriginAuthorizationManager agentCeiling;

    SecurityFailureHandler(JsonMapper jsonMapper, AgentOriginAuthorizationManager agentCeiling) {
        this.jsonMapper = jsonMapper;
        this.agentCeiling = agentCeiling;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authenticationException) throws IOException {
        // Only the exception type is logged: its message can describe why a token failed.
        logger.warn("Unauthenticated request to {} {} ({})", request.getMethod(), request.getRequestURI(),
            authenticationException.getClass().getSimpleName());
        response.setHeader("WWW-Authenticate", WWW_AUTHENTICATE_VALUE);
        write(request, response, HttpStatus.UNAUTHORIZED, UNAUTHENTICATED_TITLE, UNAUTHENTICATED_CODE,
            UNAUTHENTICATED_DETAIL);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String principalName = authentication == null ? "anonymous" : authentication.getName();
        // "Not via the assistant" when the ceiling refused it; a role that lacks permission otherwise, also for an
        // allowed operation made under a grant.
        boolean refusedByCeiling = authentication != null && !agentCeiling.permits(authentication, request);
        String grantId = authentication instanceof DelegatedAuthentication delegated ? delegated.grant().id() : "none";
        logger.warn("Access denied for {} at {} {} (grant {})", principalName, request.getMethod(),
            request.getRequestURI(), grantId);
        write(request, response, HttpStatus.FORBIDDEN, FORBIDDEN_TITLE,
            refusedByCeiling ? AGENT_FORBIDDEN_CODE : FORBIDDEN_CODE,
            refusedByCeiling ? AGENT_FORBIDDEN_DETAIL : FORBIDDEN_DETAIL);
    }

    /** The grant store cannot be read: 503 and "try later". Access is never the fallback (ADR-0008 decision 6). */
    void unavailable(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Retry-After", RETRY_AFTER_SECONDS);
        write(request, response, HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE_TITLE, UNAVAILABLE_CODE,
            UNAVAILABLE_DETAIL);
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title,
                       String code, String detail) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", request.getRequestURL().toString());
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("code", code);
        body.put("timestamp", Instant.now());
        body.put("schemaValidationErrors", List.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}
