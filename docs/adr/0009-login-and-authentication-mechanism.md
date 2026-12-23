# 9. Employees sign in with Amazon Cognito; the backend validates the tokens and fails closed

Date: 2026-10-11, rewritten as a proposal on 2026-10-26

## Status

**Accepted (2026-10-29).** The owner confirmed every ⚠️ item; the two (!) items are checked in implementation. The
placeholder of 2026-10-11 is replaced by the decisions below. They rest on the
identity spike of 2026-10-26 (three sessions: a Cognito user pool, a Spring Boot resource server, a machine identity, the
delegation grant and 69 automated tests; the notes are in [docs/spikes/identity-spike.md](../spikes/identity-spike.md)
and the code is on branch `feature/PC016_identity_spike`, tag `spike/identity-v1`; neither is part of the product). The owner chose Option 1b for delegation on 2026-10-26;
that decision is recorded in [ADR-0007](0007-ai-agent-acts-on-behalf-of-the-employee.md) (amendment 9). Items marked (!) are
unverified and are checked in implementation. Nothing here is built in the product yet.

## Why this is its own ADR

Login and authentication serve every client of the API (the UI, the Postman collection, the CI smoke tests, and later the
agent), not only the AI assistant. The agent's needs are requirements on this ADR, stated in ADR-0007; the mechanism is
owned here. **Authentication (who the employee is) and delegation (how the agent acts for them) are separate decisions:**
this ADR decides the first, ADR-0007 the second.

## Context

| Source | What it fixes |
|---|---|
| Today | Security is off by default (`petclinic.security.enable=false`); when on, HTTP Basic against the `users` and `roles` tables with BCrypt. The UI has no login. Roles are `ROLE_OWNER_ADMIN`, `ROLE_VET_ADMIN`, `ROLE_ADMIN` with the hierarchy of [ADR-0006](0006-admin-role-hierarchy.md); 36 controller methods carry `@PreAuthorize` |
| ADR-0007 | The employee's password never reaches the agent; the backend verifies a signed token on every request; the agent acts only under a delegation (amendment 9) |
| ADR-0008 | Not authenticated is 401, not permitted is 403, both as one `ProblemDetail` through one path |
| ADR-0010 | Hosting on AWS (`us-east-1`), Amplify for the UI, ECS Express Mode for the API; an on-demand environment; no deployment before login exists |
| ADR-0016 | Infrastructure as code with Terraform (supersedes ADR-0013's CDK); Cognito lives in the `persistent/` root, kept when the compute is destroyed |
| `CLAUDE.md`, UI docs | No credentials in `VITE_*` variables; tokens held in memory only; security implications called out in every change |

## Decision

### 1. Employee authentication: an Amazon Cognito user pool

An Amazon Cognito user pool (Essentials tier) holds the employees, their passwords and their groups, applies the password
policy, throttling and lockout, signs the access tokens and publishes the keys. The backend becomes an OAuth2 resource
server that validates those tokens against Cognito's issuer metadata. We do not run an issuer and hold no signing key for
employee tokens.

- **Users** are created by an administrator in Cognito (no self-registration). The SPA client has no password flow.
- **Groups** `ADMIN`, `OWNER_ADMIN` and `VET_ADMIN` map to `ROLE_ADMIN`, `ROLE_OWNER_ADMIN` and `ROLE_VET_ADMIN`. The
  hierarchy of ADR-0006 and the 36 `@PreAuthorize` checks are unchanged. A missing, empty, malformed or unknown group claim
  maps to **no roles**, never to a default role (the claim is absent for a user with no groups; tested).
- **Why Cognito and not a self-run issuer** (Spring Authorization Server or Keycloak): a self-run issuer means owning signing
  keys and rotation, token lifetimes, a user store, lockout, recovery and upgrades, and (for Keycloak) a service on ECS at
  roughly 35 to 50 USD a month (estimate, not verified). Those are useful concepts but are not taken on without a compelling
  reason, and the single reason to prefer a self-run issuer, native delegation (RFC 8693 token exchange), is met another way
  (ADR-0007, amendment 9). Cognito's cost for this project is zero (free tier, Essentials, under 10,000 monthly active users).

### 2. Login: Cognito's hosted login, authorization code with PKCE, a public SPA client

- The UI redirects to Cognito's hosted login and receives an authorization code, which it exchanges with a PKCE verifier.
  There is no custom login screen: passwords are typed only into Cognito's page, and the account-enumeration, lockout and
  recovery behaviour are Cognito's. The hosted page can be lightly styled but cannot match the app's design; accepted.
- The SPA is a **public** client (no secret); only the authorization code grant is enabled; no implicit flow and no password
  flow; **exact** redirect and logout URIs are registered (the Amplify origin, and `localhost` only in the development pool).
- **The UI always sends PKCE (S256).** Cognito rejects a wrong or missing verifier when a challenge was sent, a replayed code
  and a mismatched redirect URI, but **it does not require PKCE**: in the spike a login with no `code_challenge` at all was
  accepted and returned tokens, and the app client has no setting to enforce it. The backend cannot enforce it either, because
  it only sees the final token. Protection therefore rests on four things: the UI never omits the challenge (and a UI test
  asserts it), exact redirect URIs, no other grant types, and Cognito's short-lived single-use codes. This is a documented
  residual risk, not a solved one.
- **Token handling in the UI** is a small, reviewed module written with the browser's Web Crypto API (verifier, challenge,
  state, callback, exchange) rather than an authentication library, because the project rule is memory-only tokens and common
  libraries default to browser storage; a new dependency would need its own justification. It is roughly 150 lines and is
  replaced by a library if it grows beyond that.
- **The one storage exception: the PKCE verifier and `state`.** The page is left and reloaded between starting the sign-in
  and the callback, so these two values cannot live in memory alone. The module keeps them in `sessionStorage` (this tab only,
  cleared when the tab closes) and **deletes both at the start of the callback handling**, whether the sign-in succeeds or
  fails. They are not tokens: each is random, single-use and short-lived, the verifier is useless without the authorization
  code, and `state` only ties a response to the request that began it. They hold no credential and no identity, so reading
  them (for example through XSS) gives nothing that the XSS could not already do. The access token, and anything derived from
  it, is never written to any storage. A UI test asserts that, after a completed sign-in, `sessionStorage` and `localStorage`
  hold neither value nor any token.
- **Required tests for the module** *(independent review, 2026-10-29)*. **Callback:** an error parameter, a missing `code`,
  and a missing or mismatched `state` each make no token request and return the employee to the start of sign-in; a token
  endpoint failure is handled the same way. **State:** `state` and the verifier are random and different on every attempt,
  `state` is compared with the stored value, and a callback with no stored value is rejected. **Replay:** processing the same
  callback URL a second time (a reload, the back button) finds nothing stored and is rejected without a token request, and a
  code Cognito refuses as already used ends in a clean restart, not a loop. **Cleanup:** the verifier and `state` are deleted
  at the start of callback handling on success and on every failure path, and no token is ever written to any storage. Each
  is a UI test against a fake token endpoint (no Cognito needed).

### 3. Tokens, sessions and logout

- **The access token is held in memory only.** Not in `localStorage`, `sessionStorage`, cookies or IndexedDB (the only value
  that touches `sessionStorage` is the sign-in's verifier and `state`, decision 2). A page reload
  therefore starts a new sign-in, which is seamless while the hosted login session lasts. (!) That session is documented as
  one hour, fixed and not extended by use, so the employee retypes the password at least hourly (assumption 6); verify this
  and that a full-page redirect restores the user's place.
- **Lifetimes.** The employee access token lasts **15 minutes** (Cognito allows 5 minutes to 24 hours; the spike used 5
  minutes, the minimum, which is right for the agent's machine client but too short for a person without refresh tokens). A
  shorter lifetime narrows the window in which a removed role or a logout still works; a longer one means fewer redirects. The
  UI sends the employee back to the hosted login when the token expires or a request returns 401. **A redirect must not lose
  work:** the UI keeps the state of a form in progress across the redirect (or renews the sign-in before a save), so an
  employee whose token expired while typing does not lose the edit.
- **No refresh token is used.** Cognito returns a refresh token with the authorization code; the UI discards it and never
  stores it, so no multi-hour credential exists in the browser. The cost is the redirect when the access token expires. If the
  redirect proves disruptive in use, refresh tokens held in memory only are the alternative, and this decision is reopened.
  The refresh token's validity is set to the minimum Cognito allows.
- **Clock skew.** Spring accepts a token for 60 seconds after expiry by default (measured: accepted at 330 s, rejected at
  375 s for a 300 s token). The backend sets the skew to 30 seconds.
- **Logout** discards the in-memory token, calls Cognito's logout endpoint to end the hosted session, and revokes the employee's
  active delegation grants (ADR-0007). An already-issued access token stays valid until it expires (Cognito tokens are
  stateless and the API does not check revocation); with a 15 minute lifetime that is the accepted window.
- **Role changes** reach the API with the next token (up to 15 minutes plus skew). Removing an employee's group also revokes
  that employee's grants (to be added to the backlog). Accepted for a demonstration; a production clinic would shorten the lifetime or reload roles
  for sensitive operations.

### 4. Fail closed in every deployed environment

Local development may run with security off, explicitly and documented. **Any deployed profile fails closed:**

1. The application **refuses to start** if security is disabled in the `deployed` profile, or if the issuer (https), the app
   client ids or the key source are missing or invalid. Each case is a test (the spike has eight).
2. **The default is inverted.** Security is on unless the explicit `local` profile turns it off (today
   `petclinic.security.enable` defaults to false, so a deployment that omitted the property would run open). This touches the
   local flow, the Newman tests and the Postman collection, which run with `local` (or with test tokens) from then on.
3. At run time a token that cannot be validated is rejected with **401**. Spring answers 401, not 503, when the key source is
   unreachable and no key is cached (tested); this ADR relaxes the earlier wording ("503") to "rejected, never accepted". Keys
   already cached keep existing tokens valid; a Cognito outage blocks new sign-ins only.
4. There is no fallback to anonymous or Basic access in a deployed profile; the Basic path is compiled only for local and test
   use.
5. Validation checks, beyond signature and expiry: the issuer; `token_use` equals `access` (an ID token is rejected); and
   **`client_id` is one of the registered app clients**, because Cognito access tokens carry no `aud` claim.
6. The readiness check does not report ready until security is initialised.
7. Tests: startup fails for each missing or invalid setting; an unauthenticated request to the deployed URL returns 401 in the
   post-deployment smoke test (ADR-0010); a CI check proves the deployed configuration cannot disable security.

**Implemented (2026-12-16, B-086).** The default is inverted and only the `local` profile (`application-local.properties`)
turns security off. One choice is stricter than the wording above (proposed during implementation and accepted by the
owner on 2026-12-16): the startup guard (`SecurityStartupGuard`) applies whenever `local` is not active, not only under a `deployed`
profile, so a deployment that forgets its profile is still protected. `local` together with `deployed` is refused.
Readiness needs no separate check: a failed guard stops startup, and readiness deliberately does not call the key source.

### 5. Accounts

Users and passwords live in Cognito. Employees are created, disabled and given groups by an administrator in Cognito (a
console and CLI task in the runbook, with no Add user screen). `POST /users`, the BCrypt tables and the planned Add user
screen (screen 14) are **dropped** from the deployed product (decided by the owner, 2026-10-29). The code is removed with the
login work in Release 1. **Done 2026-12-21 (the last step of the security work):** the endpoint, the `users` and `roles` tables,
their seed rows and the code are removed. Nothing needed them: HTTP Basic, including the `local` profile's, was already gone. MFA is
available in Cognito and is deferred for the demonstration (the demo users are synthetic); enable it before any real
employee uses the system.

### 6. CSRF and XSS

Tokens travel in the `Authorization` header from JavaScript and are never stored in cookies, so the browser attaches nothing
automatically and **CSRF is not a risk**; `.csrf(disable)` stays, with a comment saying why, and a test proves a
state-changing request without a bearer token is rejected. The risk moves to **cross-site scripting**, because script on the page
can read a token held in memory. Controls: a strict content security policy set as an Amplify custom header, no unescaped HTML
(React's default), no third-party scripts on the authenticated pages, and dependency scanning (backlog B-034). HTTP Basic, which
a browser can cache and resend, is not available in a deployed profile.

### 7. Testing without Cognito

Tests sign tokens with a **locally generated RSA key that exists only in test code**, shaped like Cognito's (no `aud`, `client_id`,
`token_use`, `cognito:groups`). They run the real filter chain; grants are inserted directly. Constraints, because a way to mint
tokens is itself a security risk: it is in test sources only and not compiled into or reachable from a deployed build; its key is
never a production key and never in Secrets Manager; a deployed environment cannot enable it by configuration; and a test proves
it is absent from the `deployed` profile. Because MockMvc skips the servlet container's error dispatch, the status contract
(ADR-0008) is also tested over **real HTTP** against an embedded server; the spike found a 401 turned into 403 that MockMvc
could not see.

### 8. The agent's identity

The agent authenticates to Cognito as a separate **confidential app client with the client-credentials grant only**, one scope
that names the agent and no PetClinic data, and no login flows. Its token has `sub` equal to its `client_id`, no user claims and
no groups, and the API turns it into a principal with **zero authorities**. How it is used under a delegation grant is decided in
ADR-0007. The client secret lives in Secrets Manager. Cognito bills machine-token requests (0.00225 USD each, no free tier), so
the agent caches its token until it nears expiry.

## Alternatives considered

| Alternative | Why not |
|---|---|
| A self-run issuer (Spring Authorization Server) | We would own keys, rotation, accounts, lockout and MFA; its only advantage, native token exchange, is met by ADR-0007's grants |
| Keycloak on ECS | Same responsibilities plus a service to run and about 35 to 50 USD a month (estimate); its token exchange does not clearly produce the `act` claim ADR-0007 originally wanted |
| A custom login screen against Cognito's API | The password would be typed into our page; more code, more attack surface |
| Hosted login plus refresh tokens in memory | Fewer redirects but a multi-hour credential in the page; revisit if the redirect proves disruptive |
| Refresh token or access token in `localStorage` or a cookie | Readable by any script on the page, or sent automatically (CSRF); contradicts the memory-only rule |
| An authentication library (for example `oidc-client-ts`) | A new dependency whose defaults store tokens in the browser; the module needed is small |
| Keep HTTP Basic and the `users` tables for the deployed product | No federation, no lockout or recovery, a long-lived credential in every request |

## Consequences

**Positive:**
- No password handling, user store or signing key of ours; Cognito's lockout and recovery come with it, at no cost at this scale.
- The existing role hierarchy and 36 authorization checks are unchanged.
- Fail closed is cheap and testable.

**Negative / trade-offs accepted:**
- Cognito does not enforce PKCE and has no token exchange; both are handled by us (this ADR and ADR-0007).
- Access tokens cannot be revoked before they expire, and role changes lag by up to the token lifetime.
- The hosted login page cannot be fully branded; the sign-in is a redirect.
- Local development cannot use Cognito offline (security off with `local`, or locally signed test tokens).
- The new default touches Newman, Postman and CI configuration.
- Cognito becomes a dependency of every sign-in.

## Security implications

Credential handling and storage in the browser (memory only, no refresh token), token theft and replay (short lifetime, HTTPS
only, the XSS controls above), key management (none of ours; Cognito's keys are fetched and cached), brute force and account
enumeration (Cognito's, not ours), CSRF versus XSS (decided), logout and revocation (accepted window), the effect of token
lifetime on how quickly a removed role stops working (up to 15 minutes plus skew), the test-token facility (cannot be enabled in a
deployed environment), and the PKCE limitation (residual). The agent's client secret is a standing credential with no authority
on its own; it is stored in Secrets Manager.

## Assumptions to confirm

1. Accepted by the owner (2026-10-29): a 15 minute employee access token, no refresh token, and a 30 second skew. If the
   redirects prove disruptive in use, refresh tokens held in memory only are the next step (see "Revisit if").
2. Accepted by the owner (2026-10-29): the Web Crypto module instead of an authentication library, with `sessionStorage`
   holding only the PKCE verifier and `state` across the login redirect (decision 2).
3. Accepted by the owner (2026-10-29): hosted login, lightly styled, with the limits on branding.
4. Accepted by the owner (2026-10-29): invert the security default and move local and test runs to an explicit `local`
   profile.
5. Accepted by the owner (2026-10-29): MFA deferred for the demonstration. Self-registration is not enabled in the employee
   pool; letting pet owners sign in is a later release with its own ADR.
6. (!) The hosted login session: Cognito's documentation (checked 2026-10-29, from search excerpts, not full pages) gives
   **one hour**, fixed, not extended by use or by refreshing tokens, and not affected by the access token lifetime; one page
   says the cookie "does not expire automatically", so the first UI implementation measures it, along with whether a
   full-page redirect restores the user's place. Effect: after an hour the employee types the password again, whatever the
   token lifetime or refresh token choice.
7. (!) Cognito has no setting to enforce PKCE: the app-client API (`CreateUserPoolClient`) has no PKCE parameter, the
   documentation calls PKCE a best practice for public clients, and nothing ties it to a tier (checked 2026-10-29; absence in
   the documentation, in line with the spike). Cognito accepts only S256, so `plain` is not an option.
8. The group names and the mapping are decided; the claim names follow Cognito's.

## Revisit if

- Refresh tokens become necessary for usability, or a custom login screen is wanted.
- Cognito adds PKCE enforcement or token exchange.
- Real employees use the system (turn on MFA; shorten the token lifetime or reload roles).
- A second client application needs different token handling.
- The login mechanism changes the claims or lifetimes that ADR-0007 relies on.
