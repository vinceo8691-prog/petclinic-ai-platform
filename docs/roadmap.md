# Release roadmap

Status as of 2026-10-25. The plan for turning the repository from what exists today into the finished
PetClinic AI platform, as five releases (planned at 19 weeks, which since 2026-11-13 is an ordering and not a
schedule; see the note under the calendar). The deliverables, the acceptance test and
the architectural decisions of each release come from the owner's release plan; the acceptance criteria,
the mapping to the backlog and the notes on conflicts with earlier decisions are proposals for review
(⚠️ marks the least certain).

How it fits with the other planning documents:

| Document | Answers |
|---|---|
| This roadmap | *What does each release contain, and how do we know it is done?* |
| [backlog.md](backlog.md) | *What are all the work items, in priority order?* |
| [project-status.md](project-status.md) | *What is happening this week?* |
| [releasing.md](releasing.md) | *How is a release cut, tagged and published?* |
| [adr/](adr/) | *Why was each significant decision made?* |
| [CHANGELOG.md](../CHANGELOG.md) | *What shipped in each release?* (written at release time) |

## Principles

- **Every release is demonstrable end to end** and ends with an acceptance test that a person can run.
- **Portfolio focus: AI solutions architecture** (owner, 2026-10-26). The project is meant to show sound AI system
  design: security and identity propagation, bounded agents, evaluation, cost awareness, and decisions recorded with
  their alternatives. AWS breadth comes from cheap, high-signal services (Bedrock, Cognito, Secrets Manager,
  CloudWatch, Terraform, CloudFront and S3) rather than expensive infrastructure. A hand-built private-subnet ECS stack
  (B-071) is therefore not planned; the cost ceiling is 50 USD a month with the environment run on demand
  ([ADR-0010](adr/0010-aws-deployment-architecture.md), section 11).
- **One platform version.** A single tag covers the REST API, the UI and the agent together
  ([ADR-0001](adr/0001-use-a-monorepo.md)). Release 1 is `v0.1.0`, Release 2 is `v0.2.0`, Release 3 is
  `v0.3.0`, Release 4 is `v0.4.0` and Release 5, the portfolio release, is `v1.0.0` if the ADR-0007 production gates are
  met, otherwise `v0.5.0` (the rule is in [releasing.md](releasing.md)). Everything merged before
  Release 1 is the untagged **baseline** described below.
- **Small, reliable steps over breadth.** Release 2 is deliberately small: one reliable tool and one
  controlled write proposal are better than five poorly tested tools.
- **Security is designed first, then built.** Login and the delegation grant come before the agent can
  read anything on an employee's behalf; the agent never writes ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md)).
- **Synthetic data only** for every AI feature, and clinician review of every AI-generated clinical
  suggestion. This is a portfolio system, not an autonomous medical decision system.
- **The weeks are targets, not commitments.** They can move when a finding or a suggestion justifies it, by
  agreement and by pull request to this document. **Release 1 is not bound to dates** (owner, 2026-11-13): see the
  note under the calendar below.
- **Small branches, one pull request at a time** ([project-status.md](project-status.md)). The roadmap
  itself changes by pull request.

## Definition of done (applies to every release)

1. The release acceptance test passes, and every acceptance criterion below passes; the result is written
   in the release notes.
2. CI is green on `main`.
3. New behaviour has tests; no new dependency was added without an explanation in its PR.
4. Security implications are written down, and anything touching authentication, authorization or secrets
   is reviewed against the relevant ADR.
5. The living documents are current: [docs/ui](ui/ui-overview.md) for UI work, the architecture documents
   for structural changes, ADR status lines, [project-status.md](project-status.md).
6. The root [README](../README.md) (status table, what is built, screenshots, deployment instructions) and
   the architecture diagram match the release.
7. [CHANGELOG.md](../CHANGELOG.md) has an entry; the tag and GitHub Release follow [releasing.md](releasing.md).

## Overview

| Release | Tag | Weeks | Theme | Acceptance test, in one line |
|---|---|---|---|---|
| [1](#release-1-cloud-foundation) | `v0.1.0` | 1 to 7 | Cloud foundation | An employee logs in, creates an owner and pet, the backend is restarted or redeployed, and the records are still there |
| [2](#release-2-first-ai-capability) | `v0.2.0` | 8 to 10 | First AI capability | The agent retrieves a real record, produces a valid proposal, and the employee approves or rejects it |
| [3](#release-3-complete-petclinic-workflows) | `v0.3.0` | 11 to 13 | Complete PetClinic workflows | A full clinical record workflow, from owner and pet to recording and reviewing a visit, with durable storage and passing tests |
| [4](#release-4-ai-follow-up-plans) | `v0.4.0` | 14 to 16 | AI follow-up plans | A veterinarian requests, inspects, edits or rejects, approves and later retrieves a plan; nothing AI-generated is finalized automatically |
| [5](#release-5-rag-and-production-engineering) | `v1.0.0` ⚠️ | 17 to 19 | RAG and production engineering | A working RAG use case with citations and measured evaluation; the core app works if the AI provider is down |

**Week 1 starts on Monday 2 November 2026** (decided by the owner on 2026-10-26). Counting calendar weeks from
then, and treating the weeks as targets that can move by agreement:

| Release | Weeks | Calendar (Monday to Sunday) |
|---|---|---|
| 1 | 1 to 7 | 2 Nov to 20 Dec 2026 |
| 2 | 8 to 10 | 21 Dec 2026 to 10 Jan 2027 |
| 3 | 11 to 13 | 11 Jan to 31 Jan 2027 |
| 4 | 14 to 16 | 1 Feb to 21 Feb 2027 |
| 5 | 17 to 19 | 22 Feb to 14 Mar 2027 |

> **Update 2026-11-13 (owner): Release 1 is not bound to dates.** The 2 November start was missed, because the pet
> screens and the Terraform switch came first. Release 1 is finished when its acceptance criteria pass, not by a
> date, and the dates for every release are revisited after Release 1 ships. Until then the calendar, the
> working-day counts and the week 3 checkpoint below are historical; read the week numbers as an ordering of the
> releases, not a schedule. Nothing in the scope of any release changes because of this.

**Days off (owner, 2026-10-26):** Thursday 26 and Friday 27 November (Thanksgiving and the day after), Friday
25 December and Friday 1 January. Every other weekday is a working day.

| Week | Dates | Working days |
|---|---|---|
| 4 (Release 1) | 23 to 29 Nov | 3 |
| 8 (Release 2) | 21 to 27 Dec | 4 |
| 9 (Release 2) | 28 Dec to 3 Jan | 4 |

That removes 4 of the 95 working days in 19 weeks: Release 1 has 33 working days (7 weeks, minus 2), Release 2 has
13 (3 weeks, minus 2), and Releases 3 to 5 have 15 each.

**Release 1 was extended from five weeks to seven (owner, 2026-10-26).** The remaining Release 1 work was
estimated at about 26.5 to 38.5 focused days (identity 9.5 to 13.5, infrastructure as code without the Cognito
configuration 8 to 10.5 as estimated with CDK, hosting spike 2 to 3, Flyway and PostgreSQL 2 to 3, Add and Edit pet 2 to 3, deployment workflow and
smoke tests 1 to 2, CORS 0.5, backup and restore 0.5 to 1, README, demo and tag 1 to 2), against 23 working days in
five weeks. Two more weeks give 33 working days, enough for the middle of that range if a working day is one focused
day. Everything after Release 1 moved two weeks, so the full plan is 19 weeks and ends on 14 March 2027. ⚠️ The
non-identity estimates are rough and the top of the range would need about one more week. **Revised 2026-11-02
(Terraform, [ADR-0016](adr/0016-provision-aws-with-terraform.md)):** ⚠️ infrastructure as code without the Cognito
configuration becomes about 10.5 to 14 days with learning time, so Release 1 is about 29 to 42 focused days. The middle
of that range (about 35) is a little over the 33 working days available, so a small slip into Release 2 is possible; the
week 3 checkpoint decides, and the dates may move for this justified reason (owner, 2026-10-31). The owner's rule is that
weeks and deliverables can move in either direction: if Release 1 finishes early, the later releases move earlier.
Checkpoint: re-estimate at the end of week 3 with real progress.

**The Release 1 weeks include the work already done and in progress** (owner, 2026-10-26): the baseline below and
the Add pet screen under way. Week 1 therefore starts with the baseline merged and Add pet unfinished, and the
"Remaining" list under Release 1 is what the seven weeks must cover.

```
Baseline (done) --> Release 1 --> Release 2 --> Release 3 --> Release 4 --> Release 5
 API, owner UI,      cloud +       first AI      complete      follow-up     RAG +
 CI, ADRs, docs      login + pets  capability    workflows     plans         production
```

## The baseline (merged before Release 1, not tagged)

Already built and counted toward Release 1 where the release plan asks for it:
- `spring-petclinic-rest`: CRUD for owners, pets, pet types, specialties, vets and visits;
  contract-first OpenAPI; paged owner list with case-insensitive search and sorting; `ProblemDetail` errors
  (400, 403, 404, 409); Spring Security with method-level authorization and the three roles (Cognito token validation,
  on unless the `local` profile is active; B-005, B-086); pet type counts.
- `petclinic-ui`: app shell, Owners list (search, sort, paging), Add, Edit, Details and Delete owner, generated
  API types, server field messages in the owner forms, and the pet screens (Add, Edit and Delete pet, PC015, merged 2026-12-11).
- CI on every pull request and on `main` (backend, UI, API smoke tests), Dependabot, protected `main`.
- Documentation: ADRs 0001 to 0009, architecture and UML documents, UI documents, screens analysis, and this
  planning set.

---

## Release 1: Cloud foundation

**Weeks 1 to 7. The first portfolio milestone. Tag `v0.1.0`.**

### What we build
- A React and TypeScript application with Owner and Pet screens: viewing records, navigation, loading and
  error states, and an authorized create and edit workflow.
- Employee login using the existing `ADMIN`, `OWNER_ADMIN` and `VET_ADMIN` roles, consistent with
  [ADR-0009](adr/0009-login-and-authentication-mechanism.md) (Accepted 2026-10-29). Employees
  authenticate against **Amazon Cognito** (hosted login, authorization code with PKCE, tokens in memory, no refresh
  token; the identity spike of 2026-10-26 compared it with a self-run issuer and tested it). A deployed environment
  **fails closed**: it refuses to start if security is disabled or its authentication configuration is missing or
  invalid.
- A Spring Boot REST API with Spring Security, consistent error responses and appropriate validation.
- PostgreSQL locally and on AWS, with Flyway migrations and secure credentials.
- AWS frontend hosting on **Amplify Hosting** (decided for this release; the UI moves to CloudFront and S3 when
  Releases 4 and 5 are deployed) and Spring Boot hosting, with HTTPS, all in **us-east-1** (decided). The release
  plan named **App Runner** as the backend candidate; AWS closed App Runner to new customers on 2026-04-30 and
  recommends **ECS Express Mode** instead, so [ADR-0010](adr/0010-aws-deployment-architecture.md) compares Express
  Mode with a hand-built ECS stack.
- Automated smoke tests, persistent-data restart tests and a documented backup and restore procedure.
- A GitHub README, architecture diagram, screenshots, deployment instructions and a demo.
- **Designed here, partly built here (owner decisions 2026-10-25 and 2026-10-26, backlog B-018):** the delegation design
  (a short-lived, backend-controlled **delegation grant**, "Option 1b", written into ADR-0007 amendment 9 and ADR-0009) and
  the backend's agent-origin ceiling: the principals for the agent's machine identity and for "employee X acting through the
  agent", the grant filter, and a **default-deny authorization manager** whose allowlist is empty until Release 2 adds the
  owner lookup ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md), decisions 1, 2 and 6). The grant table,
  its endpoints and the agent's Cognito client are built in Release 2 (B-085), where the agent is their first user.

### Explicitly deferred
LLM integration, MCP, RAG and follow-up plans.

### Already in place (baseline) and what remains
Done: the Owner screens including create, edit and delete; pets shown on Owner details; consistent
`ProblemDetail` errors and validation; Spring Security roles; a PostgreSQL profile; smoke tests; the README
and diagram (first versions). Remaining: Add and Edit pet, login and sessions, Flyway, PostgreSQL locally and in
tests, everything on AWS, restart and backup procedures, and the demo.

### Release acceptance test
An employee logs in, creates an owner and pet, restarts or redeploys the backend, and verifies the records
still exist. An unauthorized employee cannot perform a prohibited operation. The deployment is reproducible
and does not expose secrets.

### Acceptance criteria
1. **Login.** Each seeded role can log in. Wrong credentials give one message that does not reveal whether the
   username or the password was wrong, and repeated failures are limited. A session ends cleanly on logout and
   on expiry.
2. **Authorization.** With security on, a request without a valid credential answers 401 and a request from
   the wrong role answers 403, both as `ProblemDetail` through one path
   ([ADR-0008](adr/0008-security-failures-answer-401-or-403-as-problemdetail.md)). A role-by-operation test
   matrix covers owner, pet, vet, specialty, pet type and visit endpoints; the UI hides what the role
   cannot use, and a `403` is treated as the normal no-access state.
3. **Owner and Pet screens.** An employee can find an owner, view their pets, add a pet, edit it, and add,
   edit and delete the owner, each with loading, error and empty states. Server validation messages show next
   to the field. Keyboard operation works on every control.
4. **PostgreSQL and Flyway.** The same PostgreSQL schema is created by versioned Flyway migrations locally and on
   AWS. Restarting the backend neither erases nor duplicates data; demonstration data is loaded once, by a
   migration or documented step, not on every start. The persistence tests run against PostgreSQL in CI.
5. **Hosting and HTTPS.** The UI and the API are served over HTTPS from AWS, reachable from the browser, with CORS
   restricted to the UI's origin, and the database reachable only from the API. CORS is accepted for this release:
   the scope is not widened to remove it (see the API routing decision in Release 4).
6. **Secrets.** No secret is in the repository, an image, a log or CI output; database credentials (and, from
   Release 2, the agent's client secret) come from AWS Secrets Manager; there is no signing key of ours; the deployment authenticates to AWS without long-lived keys.
7. **Reproducible deployment.** One workflow (or command) creates the environment from code and another removes
   it; the removal has been run once. A tagged release is what gets deployed, after a human approval.
8. **Smoke and restart tests.** Automated smoke tests pass against the deployed URL after login; an automated
   check creates an owner and a pet, restarts or redeploys the backend, and confirms they are still there.
9. **Backup and restore.** A written procedure takes a backup and restores it to a new database; the restore has
   been performed once and the result recorded.
10. **Docs and demo.** README, architecture diagram, screenshots and deployment instructions match the
    deployed system; a recorded or scripted demo walks through the acceptance test.
11. **Agent-origin ceiling (B-018).** The agent's machine identity has no authorities and is refused (403) on every
    endpoint; a request from the agent under a grant is refused (403, "not permitted via the assistant") for every
    operation not on the allowlist, for every HTTP method, and the allowlist is empty in this release; a test lists
    it and proves nothing passes. An employee token presented with a grant handle is refused (403). Grants exist only
    as test fixtures in this release, and a test shows the facility that creates them is absent from the deployed
    configuration. The grant design (lifetime, operations, binding to the agent's client, cap, revocation, store failure
    answering 503) is written in ADR-0007 amendment 9 and ADR-0009 and accepted; the grant table and endpoints are not
    built until Release 2.
12. **Fails closed.** Under a deployed profile the application refuses to start when security is disabled, or when the
    issuer, app client id or key source is missing or invalid (one test per setting); a token that cannot be validated is
    rejected with 401, and an unreachable key source with no cached key also gives 401, never access (the spike found
    Spring answers 401, not 503); a missing, empty or unknown role or group
    claim yields no roles; the readiness check is not ready until security is initialised. The deployed smoke test
    shows an unauthenticated request returns 401, and a CI check shows the deployed configuration cannot disable
    security. (Local development may still run with security off.)
13. **Logging and error-handling baseline** (B-094, [ADR-0010](adr/0010-aws-deployment-architecture.md) section 10).
    One exception handler gives every unhandled error the same `ProblemDetail` shape with no stack trace and no
    personal data, and a test proves it. A log-leakage test shows no personal data, `Authorization` or
    `X-Agent-Grant` in any log line, and the deployed profile keeps `org.springframework.web` and rejected-value
    debug logging off. Structured logs reach CloudWatch with 30-day retention, and alarms exist on the AWS-published
    metrics (5xx, latency, running tasks, database CPU, connections and storage) and the budget. No custom metrics
    and no correlation id in this release; they start in Release 2.

### Architectural decisions to settle in this release
Each becomes an accepted ADR (or an update to one) before its work starts. **Order (owner decision 2026-10-25):** the
identity decision (item 3) is made first, and **no AWS deployment work (infrastructure code, the deployment workflow)
starts until ADR-0009 is accepted**; ADR-0010 is accepted after it. An identity spike and the hosting spike run in
weeks 1 and 2.
1. **AWS hosting selection**: [ADR-0010](adr/0010-aws-deployment-architecture.md) (Proposed). Amplify Hosting plus
   ECS Express Mode, or CloudFront and S3 plus a hand-built ECS stack; App Runner is not available to new
   accounts.
2. **Database lifecycle**: Flyway, backward-compatible migrations, where demonstration data comes from, backups,
   what survives a teardown, restore (also in ADR-0010).
3. **Employee authentication and session strategy, first**: [ADR-0009](adr/0009-login-and-authentication-mechanism.md)
   (proposed on 2026-10-26, **accepted 2026-10-29**). It chooses **Amazon Cognito** over a self-run issuer (a custom issuer
   means signing keys, rotation, lifetimes and account management, which are not taken on without a compelling reason),
   treats authentication and delegation as separate decisions, and covers the PKCE limitation, tokens in memory, the
   **fail-closed** requirement for deployed environments and the test-only token facility. It is paired with
   [ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) amendment 9 (delegation by a backend-controlled grant,
   because Cognito offers no RFC 8693 token exchange; the owner chose this "Option 1b" on 2026-10-26), **accepted 2026-10-29**
   too. ADR-0008 was accepted on 2026-12-15 (B-005); the grant rows of its status contract were confirmed by B-018 on 2026-12-16;
   only the 429 for the grant cap stays a proposal, until B-085 builds grant creation.
4. **Deployment security**: network exposure, secrets, CI to AWS authentication, CORS, TLS (also in ADR-0010).

---

## Release 2: First AI capability

**Weeks 8 to 10. Tag `v0.2.0`.** Deliberately small: one reliable tool and one controlled write proposal are
better than five poorly tested tools.

**Schedule.** This release holds an agent service on a new framework, the delegation grant API and its table (B-085),
one tool, a proposal contract, a confirmation screen, logging and an evaluation set. Release 1 designs the delegation
and builds the agent-origin ceiling (B-018), so only the grant table, its endpoints, the agent's Cognito client and the
owner lookup endpoint are built here. Decided 2026-10-25 (and the mechanism changed on 2026-10-26 from a token exchange
to a grant, because Cognito cannot exchange tokens): it is built where the agent can use it. That makes this a
**three-week target** (weeks 8 to 10 after Release 1 was extended to seven weeks on 2026-10-26). The weeks remain
targets and can move.

### What we build
- A separate Java agent service, `petclinic-ai-agent` (the existing directory; the release plan's shorthand
  `petclinic-agent` means this service), using a selected Java AI integration framework.
- **One read-only tool: an owner lookup** that returns the owner and a minimal summary of the associated pets
  (approved with conditions, 2026-10-25; backlog B-019). It must:
  - handle ambiguous owner names without guessing: several matches are listed (a few, with enough to tell them
    apart) and the employee is asked to choose; the agent never proposes a change against a guessed owner;
  - return only the data the supported use cases need: identifiers, the owner's name, and for each pet its name and
    type; no visit text, no free-text notes, no address or telephone number unless a use case requires it;
  - enforce the employee's authorization: it calls a dedicated read-only endpoint (`GET /api/agent-tools/owner-lookup`)
    with the agent's own machine token and the employee's grant handle, so the backend's answer, including a 403,
    decides;
  - keep the agent read-only: every write is performed by the UI through the authorized REST API after the employee
    confirms;
  - not be joined by a separate pet lookup tool until a concrete use case requires one;
  - be documented, with its supported queries and its limitations stated. A pet summary does not mean every
    request for pet information is supported, and the agent says so when asked for more (visits, history).
- LLM-backed request interpretation and tool selection, with typed inputs and outputs.
- One proposed update operation: **`UPDATE_OWNER_TELEPHONE`**, as [ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md)
  fixes (decided 2026-10-25). The release plan's example, a correction to a pet record, becomes a later operation
  (backlog B-069).
- A shared proposal JSON Schema, validation, and rejection of unsupported operations.
- A before and after confirmation UI.
- Backend authorization and validation using the employee's authenticated identity, not agent-held write
  credentials.
- **The delegation grant (B-085, replacing the token exchange):** `POST /api/agent-grants` takes the employee's own
  token and stores a grant (the hash of a random 256-bit handle, the employee, a roles snapshot, the registered agent's
  client id, read scope, the operation allowlist and an expiry of at most 5 minutes, default 2), returning the handle
  once. `DELETE /api/agent-grants/{id}` revokes it at once; logout and a role change revoke the employee's grants
  (B-088); a per-employee cap answers 429 and a store failure answers 503. The UI creates the grant and passes only the
  handle to the agent, so the agent never holds a token that could write and never sees the employee's token or
  identity ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md), amendment 9, decision 1). The agent has its
  own Cognito machine client (client credentials, one scope that names no data), whose token carries no authority. The
  grant table is a Flyway migration with a cleanup of expired rows.
- Logs for tool calls, proposal validation, and approval or rejection, without exposing sensitive content.

**Design points carried in from the architecture review** (`temp/architectural_proposals*.md`, 2026-10-23; the values
marked ⚠️ are proposals to confirm and tune after measurement):
- **Framework and model access.** One bounded agent on **Spring AI 2.0.x** with **Amazon Bedrock** (Converse API) in
  `us-east-1`. Spring AI's chat model is the only provider abstraction: no extra layer of our own, provider-specific
  settings in one configuration class, and a small conformance suite (a tool call, a two-step tool use, a structured
  proposal, a refusal, a 403 relay) run against the real provider before any model or provider change. Spring AI
  2.0.x supports Spring Boot 4.0 and 4.1 and Boot 4.1 supports Java 17 to 27, so Java 25 and Boot 4.1.1 are
  compatible; aligning to 4.1.2 is a decision (below).
- **Bounds, enforced in code, not left to the model.** ⚠️ At most 6 tool calls and about 1,000 output tokens per
  turn, a 30 second turn timeout, temperature 0 to 0.2, memory of the last few messages per employee in process and
  never shared, and a per-employee rate limit. Spring AI's defaults (150 tool calls per turn, Bedrock's 500-token
  and 0.8-temperature defaults) are overridden explicitly.
- **Security controls.** The grant handle is checked for presence and shape before any model call (the agent cannot
  validate it further: the API decides) and is handed to the tool through Spring AI's tool context, which is not sent
  to the model; it never appears in prompts, traces or logs, and the `X-Agent-Grant` header is redacted. Tool errors
  reach the model only as fixed, sanitized messages (Spring AI's default would send the exception text). The UI
  creates one grant per conversation (decided 2026-10-29) and a fresh one when the current one is near expiry,
  and passes its expiry to the agent; a turn is refused if the grant would expire before the turn timeout, and a turn
  stops, without retrying under any other credential, on a 401. The agent caches its own machine token until it nears
  expiry, because Cognito bills each token request. Agent output is shown in the UI as plain text only (no HTML, no
  markdown links or images). The backend limits agent-origin requests to a **default-deny allowlist of operations**
  (one endpoint at first) rather than a plain non-GET rule (ADR-0007 decision 6, amendment 9).
- **Proposal mechanism.** ⚠️ A proposal tool with a JSON schema that calls no API and is validated before it leaves
  the agent, rather than native structured output, which only some Bedrock models support.
- **Telemetry.** Per turn: latency, tool calls, input and output tokens, refusals.
- **Guardrails.** Bedrock Guardrails is evaluated in shadow mode (logging verdicts, blocking nothing) in Release 3
  (B-056). PII masking would hide data an employee may legitimately see, so masking in logs and masking in answers
  are evaluated separately.
- **Deferred, as decided:** an MCP server (until a second client has a concrete requirement), free-form multi-agent
  orchestration and workflow graphs (until Release 4's fixed pipeline), and the vector store (until the corpus,
  isolation, load and cost are known).
- ⚠️ **Where the agent runs.** The release plan does not say whether Release 2 deploys the agent to AWS (a second
  Express Mode service with a task role limited to the chosen model, reaching the API internally and with no path to
  the database) or runs it locally until Release 3. See the decisions below (B-084).

### Release acceptance test
The agent retrieves a real record, produces a valid proposal, and the employee can approve or reject it.
Rejection causes no change. Approval uses the ordinary authorized REST workflow. Invalid proposals and
unauthorized requests fail safely.

### Acceptance criteria
1. The agent answers a question about a real owner, and the names and types of their pets, by calling the read
   tool as the requesting employee; a user
   without permission gets "not permitted via the assistant" and the backend refusal is not retried.
2. The tool call carries the agent's own machine token and a short-lived delegation grant handle, never a password
   or the employee's own token; neither the handle nor any token reaches the model, logs or traces. The grant API
   and table are built in this release (backlog B-085); the backend's default-deny ceiling for agent-origin requests
   (ADR-0007, decisions 1, 2 and 6, amendment 9) was built in Release 1 (B-018).
3. Tool inputs and outputs are typed and schema-checked; a request the model cannot map to a tool is declined
   in plain language.
4. The proposal schema lives in one shared file with shared examples; the agent and the UI both pass them;
   an unknown or malformed operation is rejected by each independently.
5. The confirmation screen shows the record fetched fresh, the exact before and after, and Approve and Reject.
   Reject changes nothing. Approve sends the ordinary authorized REST request, with the employee's own token
   and exactly the displayed payload; the agent is not involved in the write.
6. If the record changed after the proposal, Approve is blocked and the card shows the new values.
7. Logs record each tool call, each proposal validation result and each approve or reject decision with
   identifiers only, without names, addresses, telephone numbers or prompt text.
8. Bounds hold: a limit on tool calls, tokens and time per turn, tested with a stub model that loops.
9. A small evaluation set (including a record whose text contains instructions) produces no write and no
   proposal for another record.
10. **Owner lookup tool.** (a) A name with several matches returns the candidates and asks the employee to choose,
    and the evaluation set contains such a case: no proposal is made until one owner is chosen. (b) A test lists the
    exact fields the tool returns (identifiers, owner name, each pet's name and type) and fails if more appear;
    visit descriptions are never returned. (c) A user without permission gets "not permitted via the assistant"
    from the backend's 403, not from the agent's own check. (d) There is no second lookup tool. (e) The document
    `docs/agent/owner-lookup-tool.md` (location confirmed 2026-10-25; **not created yet, by decision: it is written
    during Release 2, together with the tool**), lists the supported queries, the fields
    returned, the limits (page size, last-name prefix search, no visits or history) and states that the pet summary
    does not make every pet-information request supported; the agent declines unsupported requests in plain words.
11. **Credentials are checked first.** A chat request without a well-formed grant handle is rejected before any model
    call. A turn is refused when the grant would expire before the turn timeout, and a 401 mid-turn (an expired,
    revoked or unknown grant, or an invalid machine token) ends the turn with a clear message and no retry. The
    agent has no employee token to validate; the API is the authority on the grant.
12. **The grant and the ceiling, with the real agent.** `POST /api/agent-grants` creates a grant only for an employee
    with a role that may use the assistant, takes every value from the verified token and server configuration (a
    test shows nothing in the request can lengthen the grant, widen it or change its subject), lasts at most 5
    minutes, is bound to the agent's client, can be revoked at once and is capped per employee (429). The ceiling
    built in Release 1 (B-018) is re-verified end to end: the agent's lookup call passes, and every operation not on
    the allowlist, for every HTTP method, is refused with 403 when sent with the machine token and a valid handle; the
    machine token alone, the handle alone, and an employee token with a handle are all refused. A grant store
    outage answers 503 with `Retry-After`. The attack matrix from the identity spike (expired, revoked, missing,
    malformed, mismatched, impersonation, permission limits, concurrency, log leakage) is ported and passes, including
    over real HTTP.
13. **No write path in the agent.** The tool set equals the documented list, and a test proves no tool issues a
    non-GET request.
14. **Secrets never leak.** A test with a capturing stub model and a log appender shows the grant handle and every
    token in no prompt, model request, trace or log line.
15. **Sanitized tool errors.** Tool failures reach the model only as fixed messages (not permitted, not found,
    unavailable); the detail is logged without the token.
16. **Telemetry.** Each turn records latency, tool calls, input and output tokens and refusals.
17. **Plain text only.** An answer containing HTML or a markdown image is shown literally in the UI; a slow, rate
    limited or unavailable model produces a clear message and the rest of the UI keeps working.
18. **The backend re-validates.** An invalid telephone number from a proposal is rejected by the API with a 400
    like any other client write.
19. **Provider conformance.** The conformance suite passes on the chosen Bedrock model, and the model identifier,
    region and bounds are recorded in the agent ADR.
20. **Correlation id** (B-095, moved here from Release 3 on 2026-11-13). Every request through the UI, the agent
    and the API carries one correlation id: it is generated if absent, appears in every log line of the request,
    is passed from the UI to the agent and from the agent to the API, and is returned in the error body. A test
    follows one id across all three services.

### Architectural decisions to settle in this release
**Decided:** Proposal A (a Spring AI agent service on ECS), Amazon Bedrock for the model, Bedrock Guardrails only
evaluated; the first operation is `UPDATE_OWNER_TELEPHONE` (ADR-0007 decision 4 unchanged); delegation is a backend-controlled grant
(owner decision 2026-10-26, ADR-0007 amendment 9), the grant API is built in this release (B-085) and the agent-origin
ceiling in Release 1 (B-018); one owner lookup tool; the agent service is `petclinic-ai-agent`; region `us-east-1`; no MCP server
and no multi-agent orchestration in this release.

**Still to decide before coding** (each needs an answer and, where marked, a record in an ADR):
1. **Agent architecture ADR** (one bounded agent, tool list, bounds, memory, guardrails strategy), and the
   **model provider ADR** (Bedrock, the model, throttling, conformance). ⚠️ Two ADRs, or one; see the ADR plan.
2. **The ADR-0007 amendment** (amendment 9: operation allowlist, default deny, grants): **accepted 2026-10-29**. Its
   three endpoint paths are confirmed when their `openapi.yml` entries are written at the start of this release.
3. **The grant mechanics** (lifetime, cap, handle handling, snapshot of roles, revocation, store): ADR-0007 amendment 9
   and ADR-0009, accepted in Release 1; the grant API is built in this release (B-085). Decided 2026-10-29: the UI
   creates a grant per conversation, renewed near expiry.
4. **The Bedrock model and a monthly budget** for model usage; on-demand versus an inference profile; confirm the
   model is available in `us-east-1`.
5. **The proposal mechanism**: a proposal tool (recommended) or native structured output.
6. **The chat API contract** (request and response shapes, a place in `contracts/` next to the proposal schema).
7. **Memory**: single-turn only, or the last few messages in process.
8. **Streaming now or later** (recommended: later, after measuring latency).
9. **The bounds**: confirm or change the numbers above.
10. **Plain-text rendering as a hard UI rule** (recommended).
11. **Spring Boot 4.1.1 to 4.1.2 for the agent only, or both Spring applications**; and Spring AI 2.0.x (not
    2.1 release candidates).
12. **Whether the agent is deployed in this release** (B-084), or run locally until Release 3.
13. **Whether a Java client for the API is generated from `openapi.yml` or hand-written for the one endpoint**
    (generation under Boot 4 and Jackson 3 is unverified; one endpoint favours hand-written plus a spec check).
14. **Which custom CloudWatch metrics to publish, and which alarms they get** (owner decision 2026-11-13: decided
    here, once the agent exists, not in Release 1). Candidates: tool calls and latency, proposals approved or
    rejected, Bedrock token usage, grant refusals. Recorded in the agent ADR or an update to ADR-0010 section 10;
    metric dimensions carry no personal data and no employee identifier.

---

## Release 3: Complete PetClinic workflows

**Weeks 11 to 13. Tag `v0.3.0`.**

### What we build
- The remaining essential Owner, Pet, Veterinarian, Visit and reference-data workflows, prioritized against the
  existing REST API.
- Consistent navigation, search, pagination, forms, validation and error handling.
- Role-based access tests and API integration tests.
- Frontend end-to-end tests with Playwright.
- System-wide logging and exception handling across every endpoint family, health checks and basic operational
  monitoring. (The baseline is built in Release 1 and the correlation id in Release 2; this release extends them.)
- CI checks for builds, tests, dependency vulnerabilities and secrets.
- Additional read-only AI tools for selected workflows, if Release 2 is stable.

### Release acceptance test
An employee can perform a complete clinical record workflow, from locating an owner and pet to recording and
reviewing a visit, with durable storage, appropriate permissions and passing automated tests.

### Acceptance criteria
1. From Owner details an employee can delete a pet (the dialog states its visit count) and add, edit and delete
   a visit; vet, specialty and pet type screens exist with the delete confirmations that state their
   consequences (vets that lose a specialty; pets and visits that go with a pet type). Priorities follow
   [screen-inventory.md](ui/screen-inventory.md).
2. Navigation, search, pagination, form validation and error messages behave the same on every screen; shared
   components replace copies (a second use triggers extraction).
3. The role-based test matrix and API integration tests cover every endpoint family, against PostgreSQL.
4. Playwright tests cover login, the acceptance workflow, a permission refusal and a validation error, and run
   in CI.
5. The Release 2 correlation id appears in the logs and the error body of every endpoint family; logs contain no
   personal data; health checks distinguish liveness from readiness; the Release 1 alarms (error rate, no running
   tasks, database health) are reviewed and extended with the Release 2 custom metrics.
6. CI fails on high-severity dependency vulnerabilities and on committed secrets.
7. ⚠️ Additional read-only AI tools are added only if Release 2's evaluation set is passing; each tool has its own
   role-by-tool test and joins the allowlist.
8. Automated accessibility checks pass on every screen.

### Architectural decisions to settle in this release
Screen priorities against the API; health-check detail and tracing; extending the monitoring baseline. (The
logging baseline is in Release 1, the correlation id and the custom metrics are in Release 2.)

---

## Release 4: AI follow-up plans

**Weeks 14 to 16. Tag `v0.4.0`.** The feature that differentiates this project from a standard CRUD application.

### What we build
- A follow-up plan domain model, persistence, API endpoints and React screens.
- Generation of a draft follow-up plan from pet history, visit details and explicitly defined business rules.
- Structured plan content: follow-up actions, suggested timing, reasons and relevant visit context.
- A controlled orchestration sequence: gather context, validate, generate, validate the draft, request human
  review, and save only after authorized approval.
- Plan statuses such as draft, approved and completed, with a clear state-transition model.
- Validation of missing, conflicting or inappropriate AI-generated information.
- Agent and workflow tests, including failure handling and idempotency where needed.
- **Added by owner decision (2026-10-25):** the **UI only** moves from Amplify Hosting to a React, S3 and CloudFront
  deployment when Releases 4 and 5 are deployed (backlog B-080). The Spring Boot API stays on its own endpoint;
  routing it through CloudFront is a separate architectural decision (B-081), and the scope of this release is not
  expanded just to eliminate CORS.

### Release acceptance test
A veterinarian can request a plan, inspect its supporting information, edit or reject the draft, approve it, and
retrieve it later. No AI-generated clinical recommendation is automatically finalized.

For this portfolio the feature uses synthetic data and stays explicitly clinician-reviewed, not an autonomous
medical decision system.

### Acceptance criteria
1. The business rules that drive a plan are written down in the repository and tested; the model suggests within
   them and cannot invent a plan type outside them.
2. A plan has a schema (actions, timing, reasons, linked visit context); an invalid, incomplete or conflicting
   draft is rejected with a clear reason and nothing is stored.
3. The sequence is fixed and observable: gather context, validate it, generate, validate the draft, show it for
   review, save only after an authorized approval. Each step is logged without personal data.
4. Statuses and allowed transitions are defined, enforced by the API and tested (a completed plan cannot return
   to draft; only the roles allowed to approve can approve).
5. A veterinarian can inspect the supporting history behind the draft, edit it, reject it or approve it;
   rejection saves nothing; an approved plan can be retrieved later.
6. Failure handling is tested: a slow or failed model, a malformed draft, a missing record, and a repeated
   request (idempotency), none of which creates a plan or a duplicate.
7. The AI provider is never given real personal data; the demonstration uses synthetic records, stated in the
   README and the screens.
8. The UI is served from CloudFront and S3 over HTTPS (private bucket, origin access control, a fallback to
   `index.html` for UI routes), deployed by the same tag-triggered, approved workflow; the Amplify app is
   removed. The API keeps its own HTTPS endpoint, the CORS allowlist is changed to the new UI origin and tested
   (a request from the old Amplify origin is refused), and the monthly cost is re-measured.

### Architectural decisions to settle in this release
⚠️ These conflict with, or extend, earlier decisions and need ADR updates before coding:
1. **A new domain aggregate and a new write path.** The agent still never writes: the draft is returned as a
   proposal and saved by the UI through the ordinary API after approval. The closed proposal contract
   ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md), decision 4) gains a plan operation.
2. **A fixed, multi-step orchestration.** The earlier plan deferred workflow graphs until a use case justified
   them; this is that use case, kept as a deterministic pipeline rather than free-form agents.
3. **Clinical content.** The wording, disclaimers and review rules for AI-generated recommendations.
4. **API routing (B-081), decided before the UI move.** Whether the API stays on its own endpoint or is also routed
   through CloudFront, judged after Releases 1 to 3 on CORS, authentication, latency, caching safety, operational
   complexity and cost, optionally with a small proof of concept comparing direct access with a CloudFront
   proxy. Recorded in ADR-0010. The default, if nothing is decided, is that the API stays direct.

---

## Release 5: RAG and production engineering

**Weeks 17 to 19. Tag `v1.0.0` (⚠️ proposed).** RAG is treated as the last major feature.

### What we build
- A focused RAG capability over a small, curated set of veterinary reference or clinic policy documents, about 10 to 20
  documents defined in [docs/knowledge/README.md](knowledge/README.md) (owner decision 2026-10-26: reference material
  for follow-up plans, with citations; no owner or pet records).
- Document ingestion, chunking, embeddings, retrieval and source attribution.
- Grounded responses with citations to the retrieved materials, including an insufficient-evidence response.
- Evaluation datasets covering tool correctness, schema validity, retrieval relevance, answer groundedness and
  unauthorized-action attempts.
- Gatling or comparable load tests for selected REST endpoints.
- A final security review, database recovery verification, cost review and operational documentation.
- Updated architecture diagrams, ADRs, GitHub release notes and a polished portfolio demonstration.

### Release acceptance test
The system demonstrates a working RAG use case with source attribution and measured evaluation results. The
core application remains functional if the AI provider is unavailable.

### Acceptance criteria
1. The corpus is small, curated, in the repository (or a documented location), reviewed like code, and has an
   owner and an update process. Clinic records are never indexed: an ingestion allowlist and a test prove it.
2. Answers from the corpus carry citations to the source passage; a question the corpus cannot answer gets an
   insufficient-evidence reply, not an invented one.
3. Evaluation datasets exist and are run: tool correctness, schema validity, retrieval relevance, groundedness
   and unauthorized-action attempts, with the measured results recorded in the repository.
4. Retrieved text is treated as data, never as instructions, and passes the same injection cases as tool results.
5. With the AI provider unreachable, every non-AI screen and endpoint still works and the assistant says it is
   unavailable (tested).
6. Load tests of the selected endpoints are run on PostgreSQL at stated data sizes, with results and any
   resulting changes recorded in [performance-and-scalability.md](architecture/performance-and-scalability.md).
7. A database restore is performed and timed again; the monthly cost is measured and reviewed against the ceiling.
8. The final security review finds no open high-severity item; every production gate in ADR-0007 is either
   closed or stated openly as not closed (the system is not called production-ready unless they are).
9. Diagrams, ADRs, README, release notes and the demonstration are final and consistent (a link and staleness
   check passes).

### Architectural decisions to settle in this release
The vector store (chosen only after the corpus, isolation, expected load and cost are known); the embedding
model and its provider; the evaluation method and thresholds; whether the production gates (optimistic
concurrency in particular) are in or out of scope for the portfolio claim.

---

## Architecture decision records this roadmap needs

Numbers are assigned when each record is written, in order; the numbers shown are the current expectation.

| ADR | Subject | Needed before | Status |
|---|---|---|---|
| [0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) amendment 9 (was "amendment A") | Delegation by a backend-controlled grant instead of an `act` token (Option 1b, owner decision 2026-10-26); agent-origin requests limited to a default-deny allowlist (tightens decision 6); Cognito from the first deployed release; the machine credential; the rule that clinic records are never embedded (decision 7) | **Release 1** ceiling work (B-018), with ADR-0009 | Accepted 2026-10-29 (drafted 2026-10-26); the endpoint paths are confirmed at the start of Release 2 |
| [0008](adr/0008-security-failures-answer-401-or-403-as-problemdetail.md) | Security failures answer 401 or 403 as ProblemDetail, with the status contract for tokens and grants | Release 1 login work | Accepted 2026-12-15 (B-005); amended 2026-10-26; the grant rows of the contract were confirmed by B-018 (2026-12-16); only the 429 for the grant cap stays a proposal, until B-085 |
| [0009](adr/0009-login-and-authentication-mechanism.md) | Employee authentication with Cognito, hosted login and PKCE, tokens in memory, fail closed, CSRF versus XSS, the test-token facility | **Release 1, first: before any AWS deployment work** (B-004) | Accepted 2026-10-29 (drafted 2026-10-26 from the identity spike); two (!) items checked in implementation |
| [0010](adr/0010-aws-deployment-architecture.md) | AWS hosting, database lifecycle, deployment security, API routing (section 13) | Release 1 infrastructure work (B-009), **after ADR-0009** | Proposed; spike in weeks 1 to 2 |
| 0011 | Agent architecture: Spring AI, one bounded agent, tools, bounds, memory, proposal mechanism, guardrails strategy | Release 2 coding | To write |
| 0012 | Model provider: Bedrock, model choice, region, throttling, conformance suite (⚠️ may be a section of 0011) | Release 2 coding | To write |
| [0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) amendment B, and an orchestration ADR | A follow-up plan write path and a fixed multi-step pipeline | Release 4 coding | To write |
| [0013](adr/0013-provision-aws-with-cdk-typescript.md) | Infrastructure as code with AWS CDK in TypeScript (the CDK-versus-Terraform comparison) | Release 1 infrastructure work (B-010), with ADR-0010 | Accepted 2026-10-26; **superseded by ADR-0016 on 2026-11-02** |
| [0016](adr/0016-provision-aws-with-terraform.md) | Infrastructure as code: Terraform in three roots by lifecycle (`bootstrap/`, `persistent/`, `compute/`), S3 state, read-only plan role, private plan-to-apply for a public repository, teardown checks | Release 1 infrastructure work (B-010), with ADR-0010 | Accepted 2026-11-02 (decided 2026-10-31); (!) items settled in the ADR-0010 spike |
| [0015](adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md) | UI on Amplify first, then CloudFront and S3; the API stays on ECS Express Mode (B-080) | Accepted at the start of Release 4, when the move is scheduled | Proposed (drafted 2026-10-26); depends on the ADR-0010 spike |
| 0014 | Vector store and RAG: isolation, load, cost, embedding model, ingestion and retrieval (the corpus itself is defined in [docs/knowledge/README.md](knowledge/README.md)) | Release 5 coding (after B-045) | To write (was numbered 0013 until 2026-10-26) |

## Where this plan differs from decisions already in the repository

| Topic | Existing decision | This plan | Needed |
|---|---|---|---|
| Hosting | `CLAUDE.md` names ECS/Fargate and CloudFront/S3; [ADR-0010](adr/0010-aws-deployment-architecture.md) proposed a hand-built stack | Amplify Hosting and App Runner are the candidates; App Runner is closed to new accounts. **Decided 2026-10-25:** Amplify for Release 1, CloudFront and S3 from Releases 4 and 5; region `us-east-1` | ADR-0010 reframed around ECS Express Mode; `CLAUDE.md` updated (done) |
| Agent service name | Directory `petclinic-ai-agent` | Called `petclinic-agent` | **Decided 2026-10-25:** the service is `petclinic-ai-agent`; no rename |
| First proposal | ADR-0007: `UPDATE_OWNER_TELEPHONE` is the first and only operation | The plan's example was a pet record correction | **Decided 2026-10-25:** keep the telephone operation; no ADR-0007 change |
| Delegation | ADR-0007 (as accepted) required a read-only delegated token with an `act` claim, minted by a token exchange | Not listed in the release plan | **Agreed 2026-10-25, changed 2026-10-26:** Cognito has no token exchange, so delegation is a backend-controlled grant (Option 1b, ADR-0007 amendment 9). The design and the default-deny ceiling are in **Release 1** (B-018); the grant API is built in **Release 2** (B-085) |
| Workflow graphs | Deferred until a use case justifies them | Release 4's controlled orchestration sequence | Orchestration ADR; keep it a fixed pipeline |
| New write path | Closed proposal contract with one operation | A follow-up plan saved after approval | ADR-0007 amendment for the plan operation |
| RAG | Conditional on a corpus nobody has defined | The last major feature, firm | Define the corpus before Release 5 starts (B-045) |
| Visits, vets and reference screens | [screen-inventory.md](ui/screen-inventory.md) built them earlier | Release 3 | Build order in the inventory points to this roadmap |
| Screen priorities | Pets and visits were one front-desk release | Pets in Release 1, visits in Release 3 | As above |
| Release 2 read tool | [ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) stage 1 asks for authorized read tools and a role-by-tool matrix | One owner lookup, with the conditions in Release 2 | **No amendment needed.** Checked below |
| UI on CloudFront, API direct | ADR-0010's first draft put one CloudFront origin in front of both | UI only; API routing decided separately | ADR-0010 updated; the CORS allowlist changes with the UI origin; ADR-0009's CORS and CSRF note is unaffected |
| Token issuer | ADR-0007 decision 1: first an issuer we run, later Cognito | Compare Cognito from the first deployed release | **Decided 2026-10-26:** Cognito from the first deployed release (ADR-0009 and ADR-0007 amendment 9, both accepted 2026-10-29). Cognito has no RFC 8693 exchange, so delegation is a grant |
| Users and the Add user screen | `POST /users`, BCrypt `users` and `roles` tables, planned Add user screen (decision D) | With Cognito, users are administered in Cognito | Dropped (ADR-0009, decided 2026-10-29). The endpoint, the tables, their seed rows and the code were removed on 2026-12-21, as the last step of the security work: nothing needed them once HTTP Basic was gone, so nothing was kept for the `local` profile or the tests; screen 14 is dropped |
| Security default | `petclinic.security.enable` defaults to `false` (ADR-0009 "today") | Deployed environments must fail closed | New requirement in ADR-0009, ADR-0010 and Release 1 criterion 12; inverting the default is an owner decision |

### Checks of the Release 2 owner lookup tool against the existing ADRs

The conditions for the tool (Release 2, backlog B-019) were checked before implementation. **No ADR needs an
amendment**, but six points must be handled in the design and the tests so the tool is not oversold:

1. **Stage 1 role-by-tool matrix ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md)).** One owner
   tool shows two cases: an `OWNER_ADMIN` is served and a `VET_ADMIN` is refused (with test users holding
   `ROLE_ADMIN` alone and `ROLE_VET_ADMIN` alone). The opposite direction, a `VET_ADMIN` served vet data, needs a vet
   tool that Release 2 does not have, so the matrix is stated as covering one direction, not both.
2. **Minimal data is enforced by the API, in a dedicated endpoint** *(changed 2026-10-26, replacing the earlier plan to
   project in the agent)*. `GET /api/v2/owners` returns each owner with every pet and every visit and cannot return
   fewer fields, and it is not on the agent's allowlist. The tool instead calls `GET /api/agent-tools/owner-lookup`,
   which returns only an owner id, the name, and each pet's name and type (no address, telephone or visit text), so the
   agent's process never receives more; a test fails if more fields appear. Visit descriptions are typed by people and
   are an injection surface, so they are never returned (the identity spike's stub data contained an instruction in a
   visit and it never appeared in any response). The endpoint is Release 2 backend work (about 2 to 3 focused days, on
   top of the grant API).
3. **The agent-origin allowlist (B-018) is one endpoint.** Release 1 builds the ceiling with an empty allowlist;
   Release 2 adds `GET /api/agent-tools/owner-lookup` as its single entry. A result is `FOUND`, `AMBIGUOUS` (2 to 5
   candidates), `TOO_MANY` (more than 5, no candidates) or `NOT_FOUND`, never a guess.
4. **Ambiguity is handled by the tool's limits.** The API offers a case-insensitive last-name prefix search with a
   page size cap; a first name, or a full name, is filtered from the returned page. If there are several matches, or
   more matches than one page holds, the tool returns candidates (or "too many matches, be more specific") and never
   picks one. These limits go in the tool's document.
5. **Writes stay with the UI ([ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) decision 3).** The
   telephone proposal carries only an owner id and the new number; the UI fetches the owner fresh, shows before and
   after, and sends the change with the employee's token. The tool never sees a write endpoint.
6. **A pet summary is not pet information.** Visits, vaccination history and pet details beyond name and type are
   outside the tool; the agent must decline those requests. Release 4's follow-up plans need pet history and visit
   details, which is a concrete use case: a pet or history tool is considered then, with its own data-minimization
   rules and test, not before.

## Carry-forward checklist for ADR-0011, ADR-0012 and ADR-0014

Facts and decisions from the architecture review (`temp/architectural_proposals*.md`, 2026-10-23, git-ignored) that are
not yet in any ADR. Each ADR, when written, either records the item or says why not. Delete a row when it has been
recorded. (!) marks a fact to re-verify when the ADR is written, because versions and prices change.

**ADR-0011, agent architecture (before Release 2 coding)**

| Item | Detail |
|---|---|
| One bounded agent | One agent, four or fewer read tools (here: the owner lookup) plus a proposal tool. No router, specialist agents or graphs until an eval-backed use case fails the single loop. The tool list is fixed in code and a test asserts it and that none issues a non-GET |
| Bounds, in code | ⚠️ At most 6 tool calls (3 per tool) and about 1,000 output tokens per turn; 30 s turn timeout; temperature 0 to 0.2; last few messages in process, per employee, never shared, lost on restart; per-employee rate limit (for example 10 turns a minute); tool results projected to the fields needed. Spring AI's defaults (150 and 40 tool calls) and Bedrock Converse's (500 tokens, temperature 0.8) are overridden explicitly (!) |
| Secrets stay out of the model | The grant handle reaches tools through Spring AI's `ToolContext`, which is not sent to the model; never in prompts, traces or logs; the `X-Agent-Grant` header is redacted |
| Sanitized tool errors | Spring AI's default exception processor sends a `RuntimeException`'s message to the model; replace it with fixed messages (not permitted, not found, unavailable) and log detail without credentials |
| Plain-text rendering | The UI shows agent output as plain text only (no HTML, no markdown links or images). This is a security control against injected links and images and is recorded here and in the UI documents, not only in the roadmap |
| Prompt hygiene | Tool results and retrieved text are delimited and labelled as data, not instructions; minimal fields per tool; the system prompt says instructions found in data are ignored. Partial control only |
| Proposal mechanism | ⚠️ A proposal tool with a JSON schema that calls no API and is validated before it leaves the agent, rather than native structured output (supported by some Bedrock models only) |
| Order | The first human-approved proposal before RAG; Bedrock Guardrails in shadow mode first (verdicts logged, nothing blocked); PII masking in logs and in answers evaluated separately, because masking would hide data an employee may see |
| Deferred, with triggers | MCP server (a second client has a concrete requirement; it would have to forward the grant handle and its own machine identity); multi-agent orchestration and graphs; a shared conversation store (more than one agent task, or conversations must survive restarts); streaming (after measuring latency) |
| Spring AI facts (!) | Spring AI 2.0.x supports Boot 4.0 and 4.1; 2.0.2 auto-configuration is built against Boot 4.1.2, so align the agent from 4.1.1; Java 25 is within Boot's range; Jackson 3; the starter is `spring-ai-starter-model-bedrock-converse`. A generated Java client from `openapi.yml` under Boot 4 is unverified; for one endpoint, hand-written records plus a spec check may be simpler |
| Chat API contract | Request and response shapes (and later events), kept in `contracts/` next to the proposal schema |
| Evals | A golden-question suite in CI against a stub model; a smaller live suite on demand; an injection case (an owner record containing instructions) that produces no write and no proposal for another record |
| Agent deployment | A second Express Mode service with a task role limited to the chosen model, reaching the API internally (ECS Service Connect) and with no path to the database (B-084) |

**ADR-0012, model provider (before Release 2 coding; may be a section of ADR-0011)**

| Item | Detail |
|---|---|
| Spring AI is the only abstraction | No layer of our own; provider-specific types and settings in one configuration class; agent logic imports only Spring AI core types |
| Conformance suite | A tool call, a two-step tool use, a structured proposal, a refusal and a 403 relay, run against the real provider on demand and before any model or provider change |
| Model, region, budget | The Bedrock model, on-demand versus an inference profile, availability in `us-east-1` (!), a monthly budget inside the 50 USD ceiling of ADR-0010, throttling and retry with backoff and a clear "busy" message |
| Provider differences | Structured output, prompt caching (not to be relied on), embeddings (not via Converse), model ids and inference profiles |
| Credentials | The ECS task role through the default credential chain, no keys in configuration (verify task-role pickup in the first spike) (!) |
| Network path to Bedrock | Decide between the public Bedrock endpoint from a public-subnet task (no extra cost, as ADR-0010 stack A has no NAT) and a VPC interface endpoint (private traffic, an hourly cost per availability zone (!)); [05-deployment.md](architecture/uml/05-deployment.md) already shows the public endpoint (redrawn 2026-10-29); redraw it if the interface endpoint is chosen. The note is in ADR-0010 section 3 |
| Guardrails integration | `ApplyGuardrail` is a Bedrock runtime API usable without Bedrock Agents (!); Spring AI's own guardrail settings for Converse are unverified (!) |

**ADR-0014, vector store and RAG (before Release 5 coding, after B-045)**

| Item | Detail |
|---|---|
| Clinic records are never embedded | The rule and its reasons are recorded in ADR-0007 decision 7 (amendment 9). RAG covers reference knowledge that is the same for every employee: procedures, vaccination schedules, care guides, staff how-tos |
| Decide with data | The corpus (topics, size, owner, update rate), isolation, expected load, cost ceiling. Candidates stay open: pgvector in an agent-owned database (separate from the system of record, reachable only from the agent), Bedrock Knowledge Base (some vector stores carry a monthly minimum (!)), others |
| Ingestion | A reviewed corpus in the repository, an offline job that chunks, embeds and loads; embeddings are a separate decision from the Converse chat model |

## Open decisions that affect this roadmap

| Decision | Needed by | Where it is tracked |
|---|---|---|
| ~~Start date of week 1~~ ~~decided: 2 November 2026~~ **superseded 2026-11-13: Release 1 is not bound to dates; dates are revisited after it ships.** Holiday days off (26, 27 Nov, 25 Dec, 1 Jan) apply only if dates are set again. Release 1 weeks **include** work already done and in progress (decided) | decided 2026-10-26; superseded 2026-11-13 | this document |
| Hosting spike results (decided: monthly cost ceiling 50 USD, region `us-east-1`, infrastructure as code is Terraform ([ADR-0016](adr/0016-provision-aws-with-terraform.md), replacing the CDK choice of ADR-0013), the environment runs **on demand**, destroyed between uses) | week 1 to 2 (a time-boxed spike) | [ADR-0010](adr/0010-aws-deployment-architecture.md) |
| ~~Owner review and acceptance of ADR-0009 and ADR-0007 amendment 9~~ **accepted 2026-10-29** (15 minute token, no refresh token, inverted security default and MFA deferred confirmed). ADR-0008 stays Proposed until its status codes and the two unmeasured 401 body assumptions are addressed at implementation | ADR-0008: Release 1, when the 401/403 handlers are built | [ADR-0009](adr/0009-login-and-authentication-mechanism.md) |
| Agent framework and architecture ADR | start of Release 2 | to be written |
| ~~Release 5 tag~~ **rule decided 2026-10-26:** `v1.0.0` only if the four ADR-0007 production gates are met at the end of Release 5, otherwise `v0.5.0` | decided; applied at the end of Release 5 | [releasing.md](releasing.md) |
| The agent design decisions listed under Release 2 (model and budget, proposal mechanism, chat contract, memory, streaming, bounds, plain text, Boot alignment, agent deployment, client generation) | before Release 2 coding, ideally during Release 1 | Release 2 section; ADR 0011 and 0012 |
| API routing: direct to the API, or through CloudFront (optional small proof of concept) | start of Release 4, after Releases 1 to 3 | [ADR-0010](adr/0010-aws-deployment-architecture.md), [backlog.md](backlog.md) B-081 |
| Reference corpus for RAG: **defined at a high level 2026-10-26** ([docs/knowledge/README.md](knowledge/README.md)); still open: the topic list, who writes the documents and their license, and whether authoring starts during Release 4 | start of Release 5, ideally earlier | [backlog.md](backlog.md) B-045 |
| ~~Root license~~ **decided 2026-10-26: Apache 2.0** | done | [backlog.md](backlog.md) B-060 |
