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
 * (missing, malformed, expired or otherwise invalid token), 403 when it is authenticated but not permitted. Both
 * write the same RFC 7807 body shape as {@code ExceptionControllerAdvice}, with a stable {@code title} and
 * {@code code} that clients can rely on.
 * <p>
 * Two rules matter here. The status is set with {@code setStatus}, never {@code sendError}: {@code sendError} makes
 * the servlet container re-dispatch to {@code /error}, where the request is authorized again and a 401 became a 403
 * (found in the identity spike). And the body and the log never contain the token, the missing role or the reason a
 * token failed.
 */
public class SecurityFailureHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String UNAUTHENTICATED_TITLE = "Unauthenticated";
    static final String UNAUTHENTICATED_CODE = "AUTHENTICATION_REQUIRED";
    static final String UNAUTHENTICATED_DETAIL = "Authentication is required to access this resource";
    static final String FORBIDDEN_TITLE = "Forbidden";
    static final String FORBIDDEN_CODE = "ROLE_NOT_PERMITTED";
    static final String FORBIDDEN_DETAIL = "You do not have permission to access this resource";
    static final String WWW_AUTHENTICATE_VALUE = "Bearer";

    private static final Logger logger = LoggerFactory.getLogger(SecurityFailureHandler.class);

    private final JsonMapper jsonMapper;

    public SecurityFailureHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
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
        logger.warn("Access denied for {} at {} {}", principalName, request.getMethod(), request.getRequestURI());
        write(request, response, HttpStatus.FORBIDDEN, FORBIDDEN_TITLE, FORBIDDEN_CODE, FORBIDDEN_DETAIL);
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
