# Prioritized backlog

Status as of 2026-12-11. Every work item known today, in priority order, each tied to the release in
[roadmap.md](roadmap.md) that needs it (R1 to R5). The Must items are the release plan's deliverables, one for
one; the rest is proposed (⚠️ marks the least certain).

[project-status.md](project-status.md) keeps this week's work and the detailed notes behind older items
(Dependabot triage, the pet type delete guard, and so on). This file is the ordered list; those notes are
referenced by item where they exist.

## How items are prioritized

| Priority | Meaning |
|---|---|
| **Must** | A deliverable of a release in the plan, or something that blocks one |
| **Should** | Raises quality or removes a known risk; the release is complete without it, but weaker |
| **Could** | A real improvement with no deadline; picked up when cheap or a release has room |
| **Later** | Deferred on purpose until a stated trigger (listed with the item), or deliberately not planned |

Size is a rough guess to help ordering, not a commitment: **S** a day or less, **M** a few days, **L** more than
a week. Order inside a table is the proposed order of work. Before starting, pick the first unfinished **Must**
of the current release; a new idea goes at the bottom of its priority table and moves when the roadmap is
reviewed.

The week numbers in the headings below only order the releases; since 2026-11-13 Release 1 has no target date
(see the note in [roadmap.md](roadmap.md)).

## Must

### Release 1: Cloud foundation (weeks 1 to 7)

| ID | Item | Size | Source and notes |
|---|---|---|---|
| B-001 | Add pet screen | M | **Done (PC015, merged 2026-12-11).** [screen-inventory](ui/screen-inventory.md) screen 3 |
| B-002 | Edit pet screen (shares the pet form) | M | **Done (PC015, merged 2026-12-11).** Screen 6; prefills from the cached owner (decision A) |
| B-003 | Rename the Owners header pill to "Clinic Management" | S | **Done (PC021).** Decided 2026-10-13; it did not ship with Add pet (PC015) and was done on its own |
| B-004 | Review and accept ADR-0009, ADR-0007 amendment 9 and ADR-0008, first. **ADR-0009 and ADR-0007 amendment 9 accepted 2026-10-29 (done):** Cognito over a self-run issuer, delegation by a backend-controlled grant (Option 1b), session strategy, browser storage, CSRF versus XSS, the fail-closed requirement. What remains is ADR-0008, which stays Proposed until its status codes and 401-body assumptions are settled when the 401/403 handlers are built | S | [ADR-0009](adr/0009-login-and-authentication-mechanism.md). Gate: no AWS deployment work (B-010, B-011) starts until it is accepted. Owner recommendation 2026-10-25; spike notes: [docs/spikes/identity-spike.md](spikes/identity-spike.md), code on branch `feature/PC016_identity_spike` (tag `spike/identity-v1`) |
| B-005 | Employee authentication on the backend with the three roles: token validation (signature, issuer, expiry, token use, app client id: Cognito access tokens carry no audience), role mapping from Cognito groups, consistent 401 and 403 | L | ADR-0008, ADR-0009. Cognito (ADR-0009); fails closed (B-086). Spike code and tests are reusable with refactoring: validators, group converter, profile guard |
| B-006 | Login and logout screens, role-aware navigation, session expiry, authorized create and edit workflow | L | Depends on B-004, B-005. A new client library (if one is used) must be justified; tokens stay in memory only (ADR-0009: a hand-written Web Crypto module; the PKCE verifier and `state` are the only values kept in `sessionStorage`, deleted at the callback); no Add user screen. Required tests for the PKCE module (callback, state, replay, cleanup): ADR-0009 decision 2. **Open decision (2026-12-21): how to test the login flow locally.** The backend never contacts Cognito locally: tests use locally signed tokens, and `h2,local` runs with security off. The real hosted login and PKCE redirect need a real pool, and ADR-0009 and ADR-0010 register `localhost` redirect URIs only in "the development pool", which no backlog item creates yet (B-010 owns the AWS stacks). Choose before building the screens: (a) create a development pool and app client with `localhost` redirects (small cost, tests the real flow locally), or (b) build the screens against `local` mode with no login and leave the real flow to B-013 on the deployed URL |
| B-018 | The backend's agent-origin ceiling: principals for the agent's machine identity (zero authorities) and for "employee X acting through the agent", the grant filter, and a default-deny authorization manager with an allowlist that is empty in this release (the owner lookup is added in Release 2); the grant design written into ADR-0007 amendment 9 and ADR-0009 | M | Design and the ceiling stay in Release 1 (decided 2026-10-25, mechanism changed 2026-10-26 from an `act` token to a grant); the grant API is B-085. Needs ADR-0007 amendment 9 accepted first; exercised by test-inserted grants until the agent exists |
| B-007 | Flyway migrations, replacing seed SQL that reruns on every start; one-time demonstration data | M | New dependency to justify in its PR; decision in ADR-0010 |
| B-008 | PostgreSQL for local development and in the persistence tests (for example Testcontainers) | M | Only H2 and HSQLDB are tested today |
| B-009 | AWS hosting selection: time-boxed spike, then accept ADR-0010 | M | App Runner is closed to new accounts; Amplify for this release; region us-east-1 (decided); see the ADR |
| B-010 | Infrastructure as code for the first AWS environment: Terraform under `infrastructure/` (`bootstrap/`, `persistent/`, `compute/`), S3 state, CI plan and gated apply | L | [ADR-0016](adr/0016-provision-aws-with-terraform.md) (accepted 2026-11-02; supersedes ADR-0013), ADR-0010. Estimate in ADR-0016: 12 to 16 focused days including learning time, of which the Cognito configuration is the identity work. The owner writes `bootstrap/` |
| B-011 | Tag-triggered deployment workflow using OIDC (no long-lived keys), image build, ECR, human approval | M | Replaces the inert `docker-build.yml` |
| B-012 | Secure credentials and exposure: Secrets Manager, CORS restricted to the UI origin, HTTPS, no secrets in logs | M | Deployment security decision. **Found in the PR #46 review (2026-12-23):** the security filter chain does not enable CORS, so the browser's unauthenticated preflight `OPTIONS` request answers 401 with no CORS headers (reproduced). The UI would be blocked on every call from a different origin; locally it does not show, because the Vite proxy makes calls same-origin and `local` has security off. Fix here: `.cors(...)` in `JwtAuthenticationConfig` with a `CorsConfigurationSource` limited to the UI origin, and a test for the preflight |
| B-013 | Smoke tests against the deployed URL, including a real Cognito login and an authenticated API call (the token validated against the real pool), and an automated persistent-data restart test | M | The Release 1 acceptance test, automated. Owns the live identity check: B-005 is verified with test tokens only (decided 2026-12-15) |
| B-094 | Logging and error-handling baseline: one exception handler giving every error the same `ProblemDetail` shape (no stack traces, no personal data), a log-leakage test, deployed-profile logging rules, structured logs to CloudWatch (30 days), alarms on AWS-published metrics and the budget | M | Added 2026-11-13. [ADR-0010](adr/0010-aws-deployment-architecture.md) section 10 ("Scope by release"); roadmap Release 1, criterion 13. Pairs with the ADR-0008 handlers (B-005). No custom metrics here (decided in Release 2). **Known gap (found 2026-12-21, removing `POST /users`):** `ExceptionControllerAdvice.handleGeneralException` catches every exception, so a request to an unmapped path (for example `POST /api/users` now) answers 500 and logs an error, instead of 404 (or 405 for a wrong method). Fix here: let Spring's no-resource and method-not-supported exceptions keep their own status, as `ProblemDetail`, and add a test. Read from the handler, not measured on an earlier commit |
| B-014 | Documented and rehearsed backup and restore procedure | S | Database lifecycle decision |
| B-087 | Custom domain for the API (registrar, Route 53 zone, ACM certificate, DNS updated by the IaC stack on each create) so the address survives on-demand recreation | S | [ADR-0010](adr/0010-aws-deployment-architecture.md) sections 3 and 12 item 6. Owner decision 2026-10-26; about 12 USD a year; depends on the Express Mode custom-domain check in the spike |
| B-015 | Role-by-operation authorization test matrix | M | The "unauthorized employee" half of the acceptance test |
| B-086 | Fail closed in deployed environments: refuse to start if security is disabled or authentication configuration is missing or invalid; reject unvalidated tokens; no roles from missing or unknown claims; readiness waits for security; tests and a CI check | M | Owner recommendation 2026-10-25; ADR-0009 "Fail closed". Decided 2026-10-29 (ADR-0009): the `petclinic.security.enable` default is inverted (secure unless the explicit `local` profile opts out) |
| B-016 | Release 1 documentation: README, architecture diagram, screenshots, deployment instructions, demo | M | README exists; evolves each release |

### Release 2: First AI capability (weeks 8 to 10)

| ID | Item | Size | Source and notes |
|---|---|---|---|
| B-017 | Agent service on the chosen Java AI framework; agent architecture ADR and model provider ADR | L | Spring AI 2.0.x (verified for Boot 4.0 and 4.1; Java 25 is in Boot's range) and Bedrock Converse in us-east-1 are the working assumption; aligning Boot 4.1.1 to 4.1.2 is a decision |
| B-085 | Delegation grant API (replaces the token exchange): the grant table (a Flyway migration, hashed handles, expiry, cleanup), `POST /api/agent-grants` and `DELETE /api/agent-grants/{id}`, per-employee cap (429), store failure answers 503, the agent's confidential Cognito client and its secret in Secrets Manager; the UI creates a grant and gives the agent only the handle | L | Moved back to Release 2 on 2026-10-25 so it is built with its first user; mechanism changed 2026-10-26 (ADR-0007 amendment 9). About 4 to 6 focused days plus 3 to 4 to port the attack tests (identity spike estimate) |
| B-088 | Revoke an employee's active grants on logout and when their groups change | S | Closes most of the role-snapshot risk (ADR-0007 amendment 9, residual risks). Added 2026-10-26. Logout revocation is automatic and never blocks logout; a group change is a runbook step with an operator-run revoke-by-subject, automation optional (ADR-0007 "Implementation checks", items 1 and 2) |
| B-019 | One read-only owner lookup tool: the owner and a minimal summary of associated pets; ambiguous names handled without guessing; only the data the supported use cases need, enforced by a dedicated backend endpoint (`GET /api/agent-tools/owner-lookup`: id, name, each pet's name and type; `FOUND`, `AMBIGUOUS`, `TOO_MANY`, `NOT_FOUND`); employee authorization enforced by the backend under the employee's grant; documented queries and limitations in `docs/agent/owner-lookup-tool.md` (location confirmed 2026-10-25; created in Release 2 with the tool, not before) | M | Approved with conditions 2026-10-25. No separate pet lookup tool until a use case requires it. Roadmap Release 2, criterion 10 |
| B-020 | LLM request interpretation and tool selection with typed inputs and outputs, bounded steps | M | |
| B-021 | Shared proposal JSON Schema, shared examples, validation, rejection of unsupported operations | M | `contracts/ai-proposals/` |
| B-022 | One proposed update operation: `UPDATE_OWNER_TELEPHONE` | M | Decided 2026-10-25: as ADR-0007 fixes; the pet correction in the release plan moves to B-069 |
| B-023 | Before and after confirmation UI; connect the assistant panel; plain-text rendering of agent output | M | |
| B-024 | Logs and audit event for tool calls, validation and approve or reject, without sensitive content | S | ADR-0007 decision 9 |
| B-025 | Evaluation set and failure and unauthorized-request tests | M | Includes an injection case and an ambiguous-name case |
| B-082 | Agent security controls: token validated before any model call and handed over through the tool context, never logged, sanitized tool errors, per-employee memory, expiry handling, plain-text rendering | M | Architecture findings; roadmap Release 2 criteria 11 to 17 |
| B-083 | Provider conformance suite (stub model in CI, real model on demand) and per-turn telemetry | M | Gate for any model or provider change |
| B-095 | Request correlation id across the UI, the agent and the API (filter, log context, error body, propagated on every hop), and the decision on which custom CloudWatch metrics to publish | S | Added 2026-11-13; the id moved here from B-033 (Release 3). Roadmap Release 2, criterion 20 and decision 14. Builds on the per-turn telemetry of B-083 |
| B-084 | Deploy the agent: a second ECS Express service, a task role limited to the chosen model, internal access to the API, no path to the database | M | ⚠️ Whether this belongs to Release 2 or Release 3 is open |

### Release 3: Complete PetClinic workflows (weeks 11 to 13)

| ID | Item | Size | Source and notes |
|---|---|---|---|
| B-026 | Visit workflows: add, edit, delete, and review a visit | M | Screens 7, 9 |
| B-027 | Remaining pet workflows: delete pet with its visit count | S | **Done (PC015, merged 2026-12-11).** Decisions E, G |
| B-028 | Veterinarian workflows: list, add, edit, delete | M | Screens 8, 10, 11 |
| B-029 | Reference data: specialties and pet types pages with consequence counts | M | Screens 12, 13; decisions B, C, H |
| B-030 | Consistent navigation, search, pagination, forms, validation and errors across screens | M | Shared components on second use |
| B-031 | Role-based access tests and API integration tests for every endpoint family | M | Extends B-015 |
| B-032 | Frontend end-to-end tests with Playwright, in CI | M | |
| B-033 | Extend logging and exception handling to every endpoint family, health checks (liveness versus readiness), tracing, and review the alarms | M | Narrowed 2026-11-13: the baseline is B-094 (Release 1) and the correlation id is B-095 (Release 2) |
| B-034 | CI checks for dependency vulnerabilities and secrets | S | |
| B-035 | Additional read-only AI tools for selected workflows (only if Release 2 is stable) | M | Each joins the allowlist with its own test |

### Release 4: AI follow-up plans (weeks 14 to 16)

| ID | Item | Size | Source and notes |
|---|---|---|---|
| B-036 | Follow-up plan domain model, persistence (a migration), and API endpoints | L | New OpenAPI schemas |
| B-037 | Follow-up plan React screens | L | |
| B-038 | Written, tested business rules for plans, and draft generation from pet history and visits | L | |
| B-039 | Structured plan content: actions, timing, reasons, visit context | M | Plan schema |
| B-040 | Controlled orchestration: gather, validate, generate, validate draft, human review, save only after approval | L | ⚠️ ADR-0007 amendment and an orchestration ADR first |
| B-041 | Plan statuses and a state-transition model | M | draft, approved, completed |
| B-042 | Validation of missing, conflicting or inappropriate AI-generated content | M | |
| B-043 | Agent and workflow tests: failure handling and idempotency | M | |
| B-044 | Synthetic demonstration data and clinician-review wording in the UI and README | S | |
| B-080 | Move the **UI only** from Amplify Hosting to React on S3 and CloudFront, with the same tag-triggered approved deployment | M | Owner decision 2026-10-25: Releases 4 and 5; [ADR-0015](adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md), ADR-0010. The API stays on its own endpoint (see B-081); do not widen the scope just to remove CORS. Cost: about neutral or lower than Amplify (S3 pennies, CloudFront's free tier, ACM certificate free; (!) verify), so the 50 USD ceiling is unaffected. Also update the CORS allowlist, the Cognito callback and logout URLs, the CSP as a response headers policy, and the SPA fallback |

### Release 5: RAG and production engineering (weeks 17 to 19)

| ID | Item | Size | Source and notes |
|---|---|---|---|
| B-045 | Define and curate the reference corpus: topics, size, owner, update rate, isolation, expected load, cost ceiling. **Defined at a high level 2026-10-26** in [docs/knowledge/README.md](knowledge/README.md) (about 10 to 20 reference documents on follow-up care, recovery, monitoring and clinic procedures, for follow-up plans with citations; no owner or pet records). Still to do: choose the topics, write and review the documents (⚠️ may start during Release 4) | M | Blocks B-046; decide the vector store only after this. No vector store, embedding model, ingestion or retrieval framework is chosen yet |
| B-046 | RAG: document ingestion, chunking, embeddings, retrieval, source attribution | L | Clinic records are never indexed |
| B-047 | Grounded answers with citations and an insufficient-evidence response | M | |
| B-048 | Evaluation datasets: tool correctness, schema validity, retrieval relevance, groundedness, unauthorized attempts | M | Results recorded in the repository |
| B-049 | Gatling (or comparable) load tests for selected endpoints | M | |
| B-050 | Final security review, database recovery verification, cost review, operational documentation | M | |
| B-051 | Updated diagrams and ADRs, release notes, polished demonstration | M | |
| B-052 | Core application keeps working when the AI provider is unavailable (tested) | S | ADR-0002 |
| B-089 | Well-Architected-style review: map the platform to the six AWS Well-Architected pillars, record gaps and accepted risks, and link each to an ADR or backlog item | S | Added 2026-10-26 (portfolio focus: AI solutions architecture). Feeds B-050 |
| B-090 | AI cost model: measured tokens and cost per turn and per workflow, monthly projections at stated usage, and the levers (model choice, bounds, prompt caching, grounding) with their effect | S | Added 2026-10-26. Uses the per-turn telemetry (B-020); results in the repository next to B-048 |
| B-091 | ⚠️ Managed-versus-owned comparison for RAG: a small time-boxed proof of concept of Bedrock Knowledge Bases against the chosen store on the same corpus and evaluation set (quality, cost, operations), recorded in ADR-0014 | M | Added 2026-10-26. Only if time and cost allow; some managed vector stores have a monthly minimum (!). Optional |

## Should

| ID | Item | Release | Size | Source and notes |
|---|---|---|---|---|
| B-053 | Reject pet and visit writes whose pet or visit does not belong to the owner in the path | R2 | S | Known gap; matters more if the AI proposes pet edits. **Gate (2026-12-10): done before any AI write tool exists, and before the pet or visit write endpoints are exposed to the agent.** The release label alone is not enough while dates float. It is a data-integrity gap, not a permission gap: only `OWNER_ADMIN` can write, and that role can already edit any owner's pets, so it matters when a client or a model supplies a mismatched owner and pet. It can be done earlier, for example in the PR that builds B-015, where a negative test fits. **Verified 2026-12-10:** `updateOwnersPet` (`PUT /owners/{ownerId}/pets/{petId}`) only checks that the owner and the pet each exist, so `PUT /owners/1/pets/99` edits another owner's pet; `getOwnersPet` does check (`owner.getPet`). The UI's Edit pet page guards on its side by looking the pet up in the owner's own list (decision A), and it uses `PUT /pets/{id}` and `DELETE /pets/{id}`, which carry no owner at all, so for the UI the guard is a convenience and not a security control. Fix: answer 404 when the pet is not in the owner's list, with a test per write; relates to the server-side enforcement in ADR-0009 |
| B-054 | Refuse to delete a pet type that pets still use (409 with the count) | R3 | M | project-status backlog |
| B-055 | Optimistic concurrency (`@Version`, `ETag`, `If-Match`) on every updatable resource | R5 | L | ADR-0007 production gate; do not call the system production-ready without it |
| B-056 | Bedrock Guardrails evaluation in shadow mode, then an enforce-or-drop decision | R3 | M | PII masking would hide data employees may see |
| B-057 | Performance measurements and the fixes they justify (N+1 on the owner page, `lower(last_name)` index) | R5 | M | [performance-and-scalability.md](architecture/performance-and-scalability.md) |
| B-058 | Accessibility checks (automated) plus a manual keyboard and screen-reader pass | R3 | M | |
| B-059 | Upgrade Vite and TypeScript majors together with the lint tooling | when scheduled | M | Dependabot major bumps were closed on purpose |
| B-060 | ~~Decide the license for the repository root~~ **Done 2026-10-26: Apache License 2.0** (root `LICENSE` and `NOTICE` added, README updated) | R1 | S | Consistent with the backend's upstream Apache 2.0 file |
| B-061 | Remove the 7 inherited upstream tags locally and protect release tags | R1 | S | [releasing.md](releasing.md) |
| B-096 | Check that real API responses match `openapi.yml` in CI (status codes, response bodies, headers), for example response validation in the controller tests or a contract test | R2 (before the agent depends on exact responses) | M | Added 2026-11-17. The generated interfaces fix method signatures only, so spec-to-controller behavioral drift is not caught by the compiler. Two incidents were found by manual comparison: the `200`-versus-`204` update and delete specs (PC010) and the `200`-versus-`201` POST specs (PC008); see [project-status](project-status.md). The TypeScript types (PC008) and the agent's REST tools both trust the spec. Library choice (a new dependency) to be justified in its PR |
| B-081 | Decide API routing: direct to the Express endpoint or through CloudFront; optionally a small proof of concept comparing the two | R4 (decide first) | S | Criteria: CORS, authentication, latency, caching safety (never cache authenticated or personal responses), operational complexity, cost. Default if undecided: direct. ADR-0010 |

## Could

| ID | Item | Notes |
|---|---|---|
| B-062 | Streaming answers (server-sent events) | After measuring agent latency |
| B-063 | Web application firewall in front of the site and API | Cost versus benefit in ADR-0010 |
| B-064 | Autoscaling tuning and scheduled scale-to-zero outside demo hours | Needs measured load |
| B-065 | Custom domain for the **site** (the API's custom domain moved to Release 1 as B-087 on 2026-10-26) | The Amplify name is enough for the UI until then |
| B-066 | (Superseded) Replace the self-run token issuer with Amazon Cognito | Absorbed into B-004: Cognito is compared from Release 1. Remains only if a self-run issuer is chosen first |
| B-067 | RDS Multi-AZ, a read replica or RDS Proxy | Decide with measurements and cost |
| B-068 | Graviton (ARM64) tasks, about 20 percent cheaper | Needs a multi-architecture image |
| B-069 | More proposal operations, starting with a pet record correction (the release plan's example) | Each needs its own contract entry and tests; B-053 becomes a Must when pet edits are proposed |
| B-070 | Dark theme, other languages | UI conventions say light theme, English only for now |
| B-071 | Move from ECS Express Mode to a hand-built ECS stack with CloudFront | **Not planned** (owner, 2026-10-26: portfolio focus is AI solutions architecture). Only if Express Mode's limits are hit or the security review requires private subnets (ADR-0010). On-demand running keeps the cost difference small; the cost is build effort |

## Later (deferred on purpose, or not planned)

| ID | Item | Trigger or reason |
|---|---|---|
| B-072 | An MCP server exposing the tools | A second client has a concrete requirement |
| B-073 | Free-form multi-agent orchestration, routers, workflow graphs beyond the fixed Release 4 pipeline | An evaluation-backed use case |
| B-074 | Server-side proposal and approval records (ADR-0007 stage 3) | Only if an execution-integrity or verified-evidence requirement appears |
| B-075 | Appointment scheduling as a new domain feature | Not in the plan; the data model has visits |
| B-076 | Multi-region deployment and disaster recovery | Not needed for a single-clinic portfolio system |
| B-077 | A mobile application | Not in scope |
| B-078 | The agent executing writes, or any delete capability | Rejected by [ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md); needs a new ADR |
| B-079 | Autonomous clinical recommendations | Not planned: every AI-generated suggestion stays clinician-reviewed |
| B-093 | Enforce that a pet is only reached through its own owner. Backend: `PUT /owners/{ownerId}/pets/{petId}` and `POST /owners/{ownerId}/pets/{petId}/visits` return 404 when the pet does not belong to `{ownerId}` (`GET` already does), with tests and the 404 in `openapi.yml`; `owner_id NOT NULL` in the PostgreSQL schema (in the Flyway migration). UI: move `api/pets.ts` to the owner-scoped endpoints and drop the client-side ownership check in `EditPetPage`. Optional: add `DELETE /owners/{ownerId}/pets/{petId}` (endpoint, `openapi.yml`, regenerated TypeScript types, tests) | Added 2026-11-11. Small (backend about 3 lines per endpoint plus tests; UI a few lines; the optional delete is medium). Today it is a data-consistency gap, not an authorization one, because every `OWNER_ADMIN` employee can already reach every owner; it becomes an authorization control when pet owners can log in ([future owner login](adr/0009-login-and-authentication-mechanism.md), new ADR). Do it as its own backend pull request after Release 1, or sooner if pet owners get accounts; the PostgreSQL `NOT NULL` rides with the Flyway migration |
| B-092 | Cost alarm that acts: a budget or CloudWatch billing alarm that notifies the owner and stops the on-demand environment as the 50 USD monthly ceiling nears | Added 2026-10-29. A forgotten running environment is the main cost risk, so the justification is concrete. Chosen over automating grant revocation on group changes (kept as a manual runbook step, B-088). Revisit when the on-demand environment is first deployed (Release 1) |

## Done (kept short; detail in project-status.md and git history)

Owner list, search, sort and paging; Add, Edit, Details and Delete owner; the owner delete fix; the 400 and 409
error mapping; generated TypeScript API types; server field messages in the owner forms; pet type counts in the
API; CI, Dependabot and the protected `main`; ADRs 0001 to 0009 and the architecture documents; the screens
analysis; this planning set.

## Maintenance

- Reviewed when a release is tagged and whenever a decision changes the roadmap.
- An item moves to **Done** in the release notes ([CHANGELOG.md](../CHANGELOG.md)), not in this file.
- ⚠️ If the list outgrows a file, move it to GitHub Issues with one milestone per release and link the
  milestones here.
