# 15. Host the UI on Amplify first, then move it to CloudFront and S3; keep the API on ECS Express Mode

Date: 2026-10-26

> A staged decision taken out of [ADR-0010](0010-aws-deployment-architecture.md) so that its trigger, its consequences and
> its exit conditions are on record. ADR-0010 keeps the Release 1 hosting detail (Amplify configuration, Express Mode,
> the database, secrets, CI, cost) and links here for the UI migration. Facts marked **(!)** are unverified; ⚠️ marks an
> assumption for the owner to confirm. Prices are approximate and are re-checked before they are relied on.

## Status

**Proposed.** The owner decided the substance on 2026-10-25 (Amplify for the first release, CloudFront and S3 for the UI
later, the API unchanged) and on 2026-10-26 (stack B is not planned). It becomes Accepted at the start of Release 4, when
the move is scheduled and Amplify's real cost and behaviour are known. It depends on the ADR-0010 spike: if the spike
shows that ECS Express Mode cannot meet the requirements in ADR-0010 section 12, ADR-0010 adopts stack B for Release 1 and
this ADR is revisited.

## Context

- `CLAUDE.md` names CloudFront and S3 as the target for the UI and Amplify Hosting as the interim host for Releases 1 to 3.
- Release 1 needs a deployed, HTTPS, secured UI quickly. It also contains login, Flyway, PostgreSQL and the pets feature
  and runs over its original five weeks, so the cheapest route to a working UI host wins there.
- The final portfolio release should show the AWS-native static hosting pattern (private bucket, origin access control,
  CloudFront, a response headers policy), which Amplify hides.
- The API runs on ECS Express Mode ([ADR-0010](0010-aws-deployment-architecture.md)): ordinary ECS on Fargate behind a
  load balancer with an HTTPS endpoint. The environment runs on demand and is destroyed between sessions, so what stays
  up between sessions (the UI host) should cost almost nothing.
- Whether the API is also served through CloudFront is a separate question (backlog B-081), judged at the start of
  Release 4 on CORS, authentication, latency, caching safety, complexity and cost.
- The portfolio focus is AI solutions architecture ([roadmap](../roadmap.md), principles). A hand-built private-subnet
  ECS stack would show AWS networking depth but costs build time in a release that already runs over.

## Decision

1. **Releases 1 to 3: the UI is hosted on Amplify Hosting** (ADR-0010 section 2), built in GitHub Actions and deployed
   by the same tag-triggered, approved workflow as the API. Its address is stable because the Amplify app is not destroyed
   when the on-demand environment is.
2. **Releases 4 and 5: the UI moves to Amazon S3 and CloudFront** (backlog B-080), a private bucket reached only through
   CloudFront with origin access control, HTTPS with an ACM certificate, a fallback to `index.html` for UI routes, and a
   response headers policy carrying the content security policy and other security headers that ADR-0009 requires. It is
   deployed by the same tag-triggered, approved workflow, and defined in Terraform
   ([ADR-0016](0016-provision-aws-with-terraform.md)).
3. **The API stays on ECS Express Mode** with its own HTTPS endpoint and custom domain ([B-087](../backlog.md)) for all
   planned releases. It is **not** moved to a hand-built ECS stack (backlog B-071 is not planned) and, by this ADR, not
   put behind CloudFront. Routing the API through CloudFront remains the separate decision B-081, taken at the start of
   Release 4; **the default if nothing is decided is that the API stays direct.**
4. **The move changes only how the UI is served.** The Spring Boot API, its endpoint and its authentication are
   unchanged. Because the browser still calls the API directly (cross-origin), the move consists of:
   - the API's CORS allowlist changes to the new UI origin, and the old Amplify origin is refused;
   - the Cognito app client's callback and logout URLs change to the new origin (the identity stack);
   - the content security policy and security headers move from Amplify custom headers to a CloudFront response headers
     policy, and are re-tested;
   - the `VITE_PETCLINIC_API_URL` build setting is unchanged (the API address is stable, B-087);
   - the Amplify app is deleted after a verified cutover, and the monthly cost is re-measured.
5. **Rollback of the move:** keep the Amplify app and its last good build until the new site has passed the deployed
   smoke tests and the tag has been used for one release; switching back is a change of the UI origin in CORS and the
   Cognito URLs.

## Alternatives considered

| Alternative | Why not |
|---|---|
| Stay on Amplify for every release | Works and is cheap, but hides the AWS-native static hosting pattern and `CLAUDE.md` names CloudFront and S3 as the target. Kept as the fallback if the move is not worth its effort at Release 4 |
| CloudFront and S3 from Release 1 | The same end state sooner, but it adds an origin-access-control bucket, a distribution, a headers policy and a deployment path to the busiest release; Amplify gets a UI online with less to build |
| Serve the API through CloudFront too (one origin, no CORS) | A separate decision (B-081) with real risks: caching of authenticated or personal responses, header handling, an extra hop, a domain and certificate for the origin. Not needed to meet any requirement; CORS with an exact allowlist already works |
| Move the API to a hand-built ECS stack (private subnets, NAT or endpoints) | The stronger network posture, but a large build item for little portfolio value in an AI solutions architecture portfolio. On-demand running keeps its extra running cost small, so the cost of doing it is effort, not money. Reconsidered if the Release 5 security review requires private-subnet tasks |
| Host the UI on the API's own container | Couples the UI's release to the API's, and the UI would be unreachable whenever the on-demand environment is destroyed |

## Consequences

**Positive:**
- Release 1 gets a UI host with the least work, and the end state matches `CLAUDE.md`.
- The UI host costs almost nothing while the environment is destroyed (approx., (!) verify: S3 storage in pennies,
  CloudFront's always-free tier of about 1 TB out and 10 million requests a month, a free ACM certificate), so the
  50 USD ceiling is unaffected and a permanent "environment is offline, watch the demo" page becomes cheap.
- The API's endpoint, authentication and Express Mode setup are untouched by the migration.
- The migration is one reviewed change set (CORS, Cognito URLs, headers policy, cutover) with a defined rollback.

**Negative / trade-offs accepted:**
- The UI is deployed twice: once to Amplify, then to a new configuration. The UI's Terraform resources are rewritten at the move.
- The browser keeps calling the API cross-origin, so CORS stays (strictly allowlisted) and preflight requests keep
  adding a round trip.
- API tasks stay in public subnets with a restrictive security group (ADR-0010 section 5), a weaker posture than private
  subnets, until the Release 5 security review decides.
- Two places carry the UI origin (CORS and Cognito); both must change together or login breaks.

## Security implications

This touches authentication redirects, CORS and security headers, so for the record:
- **Redirect URIs:** the Cognito app client allows exact URLs only. At the cutover the new URL is added, the old Amplify URL
  is removed after verification, and a test confirms a login from the old origin is refused. PKCE is always sent
  ([ADR-0009](0009-login-and-authentication-mechanism.md)).
- **CORS:** one exact origin at a time in the deployed environment; never a wildcard; the `Authorization` header is
  allowed and preflight answers without authentication.
- **Headers:** the CSP and other headers must be at least as strict after the move; a post-deployment check compares them.
  The CSP is the main XSS control because tokens are held in memory only.
- **Bucket exposure:** the S3 bucket is private, reachable only through the distribution (origin access control), with
  block-public-access on and no website endpoint.
- **Caching:** the distribution serves static files only; no API path is behind it, so authenticated or personal
  responses are never cached by it.

## Assumptions to confirm

1. ⚠️ The move happens in Release 4 or 5 as B-080 says; if it is dropped, Amplify remains and this ADR is closed as
   "not done".
2. ⚠️ The Amplify app is deleted after the cutover rather than kept.
3. (!) CloudFront's free tier and the ACM certificate on `us-east-1` (required for CloudFront) hold at the time of the move.
4. (!) The headers CloudFront's response headers policy can set cover the CSP written for Amplify.
5. (!) Express Mode's endpoint and custom domain behave as ADR-0010 section 12 expects; otherwise ADR-0010 chooses stack B.

## Revisit if

- The ADR-0010 spike fails for Express Mode (secrets, rollback, custom domain, subnet placement).
- The Release 4 decision on API routing (B-081) chooses to serve the API through CloudFront: then CORS and the Cognito
  origins change again and this ADR is amended.
- The Release 5 security review requires private-subnet tasks or a WAF in front of the site.
- Amplify proves good enough that the move is not worth the effort.
