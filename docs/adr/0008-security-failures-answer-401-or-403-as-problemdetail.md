# 8. Authentication and authorization failures answer 401 or 403 as ProblemDetail, through one path

Date: 2026-10-11

## Status

Accepted on 2026-12-15, when B-005 implemented decisions 1 to 5 and the rows of decision 6 that it owns. The rows for
the agent ceiling were built and tested by B-018 (2026-12-16); only the grant cap (429, B-085) is still a proposal (see "Assumptions to confirm"). Amended 2026-10-26: the delegation is a grant, not an `act` token
([ADR-0007](0007-ai-agent-acts-on-behalf-of-the-employee.md) amendment 9), so decisions 1, 2 and 5 and the verification list
name grants, and decision 6 adds the status contract for token and grant failures.

## Context

A request that is not allowed must answer 401 (not authenticated) or 403 (authenticated but
not permitted), never 500. The history and the current state:

- **Until 2026-10-05 a denied `@PreAuthorize` check answered 500.** The check throws
  `AuthorizationDeniedException`, and the global `@ExceptionHandler(Exception.class)` caught it
  inside Spring MVC before Spring Security's `ExceptionTranslationFilter` ever saw it.
  [ADR-0006](0006-admin-role-hierarchy.md) recorded this as "current behavior, not fixed here".
- **It was fixed on 2026-10-05** (commit `1c5624c`) with a specific
  `@ExceptionHandler(AccessDeniedException.class)` in `ExceptionControllerAdvice` that answers
  403 with a `ProblemDetail`. `AuthorizationFailureStatusTests` proves it through the real filter
  chain (`springSecurity()`); a standalone `MockMvc` cannot, because it has no
  `ExceptionTranslationFilter`. The account is in
  [authorization-denied-status-code.md](../architecture/authorization-denied-status-code.md),
  which says it is not a decision, since there was no alternative to weigh.
- **So the status code today is correct, and this ADR does not describe a live defect.** What
  it decides is how failures behave once the platform moves to tokens and an agent-origin
  cap (ADR-0007, amendment 1 and decisions 1 and 6), when the current arrangement stops being
  enough.

What the current arrangement does and does not give:

| Situation | Today | Concern at the token milestone |
|---|---|---|
| No or wrong Basic credentials | 401 from the filter chain (`BasicAuthenticationEntryPoint`) | The body is not the `ProblemDetail` the rest of the API uses (to be confirmed when implemented) |
| Authenticated, wrong role | 403 `ProblemDetail` from the advice | Works |
| Denied while **anonymous** (a path that is public but method-secured) | 403 from the advice, never 401 | The advice cannot tell anonymous from authenticated, so a client is never told to authenticate. Not reachable today because `anyRequest().authenticated()` stops anonymous requests first |
| Invalid or expired token, or a failure raised in a filter we add (the agent-origin cap) | Does not exist yet | Needs defined status codes and body |
| Any other security exception thrown inside a controller call | Falls to the general `Exception` handler: 500 | Same trap as the original bug |

## Decision

1. **Two statuses, no 500.** Not authenticated, or invalid, expired or missing credentials or
   token: **401**, with a `WWW-Authenticate` header for the scheme in use. Authenticated but
   not permitted, including a request from the agent that its grant does not allow
   (ADR-0007 decisions 1 and 6): **403**. A security failure is never 404 and never 500.
2. **One path, owned by Spring Security.** Security exceptions are not handled by controller
   advice. The general `@ExceptionHandler(Exception.class)` must rethrow
   `AuthenticationException` and `AccessDeniedException` so `ExceptionTranslationFilter`
   handles them, and the filter chain is configured with a single `AuthenticationEntryPoint`
   (401) and a single `AccessDeniedHandler` (403). Failures raised by filters we add (token
   validation, the grant filter, the agent-origin ceiling) use the same two handlers. **They answer by setting the status
   (`response.setStatus`), never `sendError`:** `sendError` makes the servlet container re-dispatch to `/error`, where the
   ceiling re-authorizes the request and turned a 401 into a 403 (found in the identity spike, finding F17, invisible to
   MockMvc). Because the translation
   filter knows whether the caller is anonymous, a denied anonymous request becomes 401, not
   403.
3. **One body.** Both handlers write the same RFC 7807 `ProblemDetail` as
   `ExceptionControllerAdvice` (`type`, `title`, `status`, `detail`, `timestamp`), with a
   stable `title` that clients can rely on, and a stable code that separates "your role lacks
   permission" from "not permitted via the assistant", so the UI can word the two differently.
4. **No leakage.** The body never names the role that was missing, token contents or the
   reason a token failed beyond a generic category. Authorization is evaluated before the
   method runs, so a denied caller learns nothing about whether a record exists.
5. **Logged, not exposed.** Denied attempts are logged at WARN with the principal (as the
   advice does today) and never with the token, the grant handle or any credential.
6. **Status contract for tokens and grants** *(added 2026-10-26, from the identity spike's attack tests; the codes are
   proposals)*:

   | Situation | Status | Notes |
   |---|---|---|
   | Missing, malformed, expired or wrongly signed token; wrong issuer, wrong token use (an ID token) or an unknown app client | 401 | Generic body, no reason given |
   | A grant handle that is present but empty, repeated, unknown, expired, revoked or issued to another client | 401 | The same answer for every cause, so a caller learns nothing about which; the agent and UI obtain a new grant |
   | Key source unreachable and no key cached | 401 | Fail closed. Not 503 (Spring's behaviour, tested) |
   | The agent's machine token with **no handle at all** (the header is absent), or with a valid grant for an operation it does not allow (every write, every other read, grant creation) | 403 | Code "not permitted via the assistant". Resolved and confirmed by the owner 2026-10-29: the caller is authenticated but has no authority, so 403; an unusable handle that is present is 401 (the row above) |
   | An employee token presented with a handle | 403 | Only the agent may use a handle |
   | An employee whose roles do not allow the operation | 403 | Code for a role lacking permission |
   | More active grants than the per-employee cap | 429 | |
   | Grant store unavailable | 503 with `Retry-After` | Never access; recovers by itself |
   | Request rejected by the servlet firewall (control characters, `..`, `;`, `//`, encoded dots) | 400, or 401 where the error dispatch rewrites it | Cosmetic difference; a custom rejected-request handler would make it a uniform 400 |

7. **The interim stays until this is built.** The advice's `AccessDeniedException` handler
   remains the live mechanism; it is replaced, not layered over, when the filter-level
   handlers produce an identical body.

## Verification required when this is implemented

Each case is tested through the real filter chain (`springSecurity()`), never a standalone
`MockMvc`, and asserts status, `WWW-Authenticate` where relevant, and the `ProblemDetail`
body:

- no credentials, an invalid token and an expired token: 401;
- a valid user without the role: 403, for a v1 and a v2 endpoint, a read and a write;
- `ROLE_ADMIN` alone passes (hierarchy, ADR-0006) and `OWNER_ADMIN` is denied `VET_ADMIN`
  endpoints;
- the agent under a valid grant attempting a write, another read, a malformed path or grant creation: 403 with the
  assistant-specific code (never data, never a success);
- each row of the status contract in decision 6, over **real HTTP against an embedded server** as well as through
  `springSecurity()`, because MockMvc does not perform the container's error dispatch;
- an anonymous request to a method-secured path that is not behind
  `anyRequest().authenticated()`: 401;
- a security exception thrown from deep inside a service is not turned into 500.

## Alternatives considered

- **Keep the `AccessDeniedException` handler in the advice permanently.** Works for the case
  it was written for, but it cannot distinguish anonymous from authenticated callers, it
  duplicates what Spring Security already does, and every new security exception type needs
  another handler or becomes a 500.
- **Remove the advice handler now.** Rejected: that reintroduces the original 500 until the
  filter-level handlers exist.
- **Return 404 for resources the caller may not see.** Rejected: method security runs before
  the lookup, so 403 is already uniform, and 404 would hide real missing records.

## Consequences

**Positive:**

- One definition of what a security failure looks like, for the UI, the agent and tests.
- A client is told to authenticate (401) instead of being told it is forbidden (403) when it
  has not logged in, which the login page needs.
- New security exception types cannot silently become 500.

**Negative / trade-offs accepted:**

- Two places are touched together (the general handler and the security configuration), so
  they must change in one pull request with the tests above.
- Until then, the 401 body from the filter chain may differ from the `ProblemDetail` shape.

## Security implications

Error responses are an information channel, so decisions 3 and 4 are security decisions: they
keep the bodies free of role names, token details and record existence. The 401 and 403
distinction also affects what an attacker can learn about whether a credential was valid
(a generic 401 for every credential failure).

**Accepted for Release 1 (owner, 2026-12-17; found by B-015): request validation runs before the role check.** Spring
validates a request body before method security runs, so a signed-in employee whose role does not allow an operation gets
400 with the field errors for an invalid body, and 403 only for a valid one (observed on `POST /api/owners`). This is an
exception to the "role does not allow the operation" row of decision 6. Nothing is read or written, and a caller with no
valid token still gets 401. What leaks is the validation rules, which the API description already shows to any signed-in
employee. Changing it would mean checking roles before the body is read, for example by repeating the role rules at the URL
level. The role-by-operation test therefore sends valid bodies.

## Assumptions to confirm

- Measured 2026-12-15 (B-005, `RealHttpStatusTests`, over real HTTP): the 401 and 403 bodies the API now sends are
  `application/problem+json` with `type`, `title`, `status`, `detail`, `code`, `timestamp` and `schemaValidationErrors`, and 401
  carries `WWW-Authenticate: Bearer` with no reason. The Spring resource server's default 401 body is not a `ProblemDetail`
  (ADR-0009); it was replaced from the start, so the default was not separately measured.
- The status codes in decision 6 that B-005 owns are confirmed (2026-12-15), over real HTTP as well as through `springSecurity()`:
  a missing, malformed, expired, wrongly signed or wrongly issued token, an ID token and an unknown app client answer 401; a role
  that lacks permission answers 403; a security exception thrown from a service answers 401 or 403, never 500. The rows for the
  agent were confirmed by B-018 (2026-12-16) with test-inserted grants: 401 for every unusable handle, 403 for the machine token
  alone and for anything outside the allowlist, 403 for an employee with a handle, and 503 with `Retry-After` when the grant store
  cannot be read. The 429 for the grant cap stays a proposal until B-085 builds grant creation. How the UI handles each is decided
  with B-006 and B-085.
- Settled by the owner (2026-10-29): the stable `title` and the two stable codes ("your role lacks permission" and "not
  permitted via the assistant") are accepted as the approach; the exact strings are written in the first implementation pull
  request and then not changed.
  Written in B-005 (2026-12-15) and now fixed: 401 has `title` "Unauthenticated" and `code` "AUTHENTICATION_REQUIRED"; 403 has
  `title` "Forbidden" and `code` "ROLE_NOT_PERMITTED" (a role lacks permission). The second 403 code, for "not permitted via the
  assistant", was written in B-018 (2026-12-16): `NOT_PERMITTED_VIA_ASSISTANT`. A grant that cannot be checked answers 503 with
  `title` "Service Unavailable", `code` "TEMPORARILY_UNAVAILABLE" and `Retry-After`.
- Settled by the owner (2026-10-29): the cosmetic difference for requests rejected by the servlet firewall (400, or 401
  where the error dispatch rewrites it) is accepted; a custom rejected-request handler is not built.
- Settled (2026-10-29): there is no login endpoint of ours. Sign-in is Cognito's hosted login, so how login failures are
  reported is decided by [ADR-0009](0009-login-and-authentication-mechanism.md).

## Revisit if

- The platform adopts an identity provider (Cognito) whose resource-server defaults write
  their own error bodies: re-check decision 3. (Cognito is adopted in ADR-0009; the Spring resource server's default 401 body
  is not a `ProblemDetail` and must be replaced by the shared handlers.)
- A new filter can reject requests: it must use the same handlers.
