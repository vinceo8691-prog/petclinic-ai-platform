# 7. The AI agent acts on behalf of the requesting employee and never writes

Date: 2026-10-10

## Status

Accepted (2026-10-11). Amended in place on 2026-10-11 and 2026-10-26 (amendment 9), and amendment 9 was accepted by the
owner on 2026-10-29; see [Amendments](#amendments). Still open: the three endpoint paths, confirmed when their
`openapi.yml` entries are written at the start of Release 2.

## Amendments

Changes made after acceptance, each marked where it applies. They are design decisions to be
implemented at the AI agent and security milestones, not now.

1. **No raw employee credentials through the agent; a token mechanism is required**
   (decision 1, decision 2, the staged table, alternatives, consequences, assumptions). The
   forwarded-`Authorization`-header interim is removed. Cognito is the eventual identity
   provider, and delegation is designed separately from it.
2. **One authoritative proposal contract, with shared contract tests** (decision 4, staged
   table, alternatives, consequences, assumptions). The Java agent, the TypeScript UI and the
   backend's audit validation must not each keep their own copy of the operation list and
   shape.
3. **Optimistic concurrency (`@Version`, `ETag` / `If-Match`) is a production-readiness
   gate, not an optional follow-up** (decision 5, staged table, consequences, revisit-if,
   new "Production-readiness gates" section). The confirm-time comparison is the portfolio
   fallback only and must not be described as production-grade.
4. **Audit information is kept distinct from independently verified evidence** (decision 9,
   production gates). The MVP keeps structured logging and makes no claim that it is a
   tamper-resistant approval history.
5. **Security failures are 401 or 403 through one path** (decision 1 item 4, decision 6).
   The old defect where a denied `@PreAuthorize` check answered 500 was already fixed on
   2026-10-05 and is tested; what is decided here is how failures behave with tokens and the
   agent-origin cap, in [ADR-0008](0008-security-failures-answer-401-or-403-as-problemdetail.md).
6. **Server-side approval records have two independent triggers** (staged delivery, decision
   9, alternatives, revisit-if). They were described as needed "only if the agent executes
   writes", which was inconsistent with decision 9: they are also what turns the audit
   record into evidence that a human approved, even when the UI executes the write.
7. **Decision 4 refinements** (four changes, added one at a time):
   1. **Location and files fixed:** `contracts/ai-proposals/` holds `proposal.schema.json` and
      `examples.json`, and nothing else to start with. The files are created when the agent
      is implemented, not before, and no later than the start of stage 2 (the first stage with
      a proposal).
   2. **The schema never describes endpoints or HTTP methods.** The expected request lives
      only in `examples.json` as test data, and the mapping lives only in UI code, so the
      model cannot influence which endpoint is called.
   3. **Consumer roles are stated.** The agent and the UI validate complete proposals; the
      backend validates only the operation metadata it consumes and keeps authorizing and
      validating business writes independently. Contract tests run in CI. The schema defines
      permitted proposal data; trusted UI code determines REST behaviour.
   4. **Scope limits and the bar for new operations.** One operation, one record and one
      resource per proposal, with a separate confirmation each; batch, deletes and
      multi-resource changes are prohibited. Every new operation needs a schema entry,
      examples, a fixed UI mapping and renderer, a defined test set, and independent backend
      authorization. Routine operations that conform need **no** ADR amendment; destructive,
      batch, multi-resource, autonomous or differently authorized operations need an
      amendment or a new ADR. (This replaces "every new operation needs an amendment".)
8. **The UI performs the token exchange, so the agent never holds a write-capable token**
   (decision 1 item 3, decision 2, alternatives, security implications, assumptions). Before,
   the agent received the employee's token and exchanged it, which left it briefly holding a
   token that could write and made "write-incapable by construction" an overstatement.
9. **Delegation by a backend-controlled grant, not a delegated JWT** (2026-10-26; owner chose Option 1b after the
   identity spike; decision 1 items 1 to 4 and the issuer path, decision 2, decision 6, the summary of the rule,
   production gate 1, the staged table, alternatives, consequences, security implications, assumptions, revisit-if).
   Amazon Cognito has no RFC 8693 token exchange, so the `act` JWT cannot be obtained from it. The UI instead asks the
   backend for a short-lived **delegation grant** with the employee's own token and gives the agent only an opaque
   handle; the agent calls the API with its own machine token and that handle. The intent of amendments 1 and 8 is
   unchanged (no employee credential reaches the agent, the UI performs the step, the backend enforces the cap); only
   the mechanism changes. The spike's findings are in [docs/spikes/identity-spike.md](../spikes/identity-spike.md); its code and 69 tests are on
   branch `feature/PC016_identity_spike`, tag `spike/identity-v1`.

## Context

[ADR-0002](0002-separate-ai-agent-from-ui-and-rest-api.md) made the AI agent a separate
deployable that reaches PetClinic data only through the REST API, with human confirmation
before any AI-initiated write. It did not say *whose authority* the agent's REST calls run
with. Checking the backend as it exists today:

- Authorization is `@PreAuthorize` on 36 controller methods in 9 controllers, using
  `ROLE_OWNER_ADMIN`, `ROLE_VET_ADMIN` and `ROLE_ADMIN`.
- Roles are not split into read and write. `ROLE_OWNER_ADMIN` gates every owner, pet and
  visit endpoint, reads included; `ROLE_VET_ADMIN` gates every vet, specialty and pet-type
  write and all vet and specialty reads. Pet-type reads accept either role.
- `ROLE_ADMIN` implies both through the hierarchy in
  [ADR-0006](0006-admin-role-hierarchy.md). `ROLE_OWNER_ADMIN` and `ROLE_VET_ADMIN` do not
  imply each other.
- There is no agent principal. Authentication is HTTP Basic against the `users` and `roles`
  tables, and is off unless `petclinic.security.enable=true`.

Two problems follow if the agent simply gets credentials of its own:

1. **Confused deputy.** Suppose the agent holds a role that can read every owner. An employee
   with only `ROLE_VET_ADMIN` is denied `GET /api/owners` directly, but can ask the assistant
   to "find owners named Davis" and receive the same data. A service with more authority
   performs an operation for a caller with less.
2. **Consent is not authorization.** A confirmation dialog in the UI shows that a human
   agreed. If the agent holds write-capable credentials, nothing in the backend stops it
   from calling a write endpoint without showing the dialog, whether through a bug, a
   compromise, or prompt injection. The agent reads text that users typed (owner names,
   visit descriptions), so injection is realistic.

## Decision

### The rule

> An AI agent must not access or modify information beyond what the requesting employee is
> authorized to access, regardless of the agent's own service credentials.

Effective permission is **the employee's authorization ∩ what the agent is allowed to
do**. The employee's authorization is the authority; the agent's own restrictions can only
narrow it, never widen it.

In short: **the agent can only read, and only what the requesting employee may read; it holds
no standing credential that can read data.** It reads under a short-lived, revocable delegation grant
bound to that employee (decision 1), its own credential carries no data authority
(decision 2), it has no write or delete tool (decision 8), and the backend refuses any
request from the agent that is not on a default-deny allowlist of read operations (decision 6). *(Amendment 9: this
previously said a "delegated token" and the agent's `act` claim.)*

### 1. Every data call carries the requesting employee's identity, as a delegation grant

All requests the agent makes to `spring-petclinic-rest` for data, reads included, are made
as the employee who asked, under a delegation grant (amendment 9). The backend's existing `@PreAuthorize` checks do the
enforcement, evaluated against the grant's employee roles; the agent does not reimplement permission logic. A `VET_ADMIN`
asking for owner data gets a 403 from the backend, and the agent relays it. The agent calls only dedicated read-only
endpoints on the allowlist (the first is the owner lookup, `GET /api/agent-tools/owner-lookup`, which returns the least
that is needed), never the general CRUD endpoints.

**The employee's password never reaches the agent.** Forwarding raw credentials (a Basic
`Authorization` header) through the agent is not an accepted implementation, not even as an
interim for the portfolio MVP. *(Amendment 1; this replaces the earlier interim of
forwarding the header per request.)*

**Required mechanism.** This is the design the implementation must meet; the login and the employee token are decided in
[ADR-0009](0009-login-and-authentication-mechanism.md). *(Amendment 9 rewrote items 1 to 4: the token exchange and the `act`
JWT are replaced by a delegation grant.)*

1. **Login and token issuance.** The employee authenticates once, over TLS, through Cognito's hosted login (authorization code
   with PKCE). Cognito returns a short-lived signed access token (a JWT) with the employee as subject, the issuer, an expiry,
   the app client id (`client_id`; Cognito access tokens carry no audience) and the employee's groups. The UI holds the token
   in memory, never the password.
2. **Verification by the backend.** `spring-petclinic-rest` becomes a resource server: on every request it validates the
   signature, issuer, expiry, token use and client id against Cognito's published keys and builds the authentication from the
   token. The existing `@PreAuthorize` checks then run unchanged.
3. **Delegation to the agent, by a backend-controlled grant, performed by the UI.** The agent never receives the employee's own
   token, because that would hand it the employee's full authority (writes included) for the token's lifetime and contradict
   decision 3. Instead:
   1. The **UI** calls `POST /api/agent-grants` with the employee's own token. Nothing in the request can influence the grant: its
      subject and roles come from the verified token, its lifetime and operations from server configuration.
   2. The backend stores a **grant**: the SHA-256 hash of a random 256-bit handle, the employee's subject, a snapshot of the
      employee's roles, the registered agent's client id, read scope, the allowlist of operations, and an expiry of **at most 5
      minutes** (default 2 minutes, adjustable). It returns the handle, once. The response holds no JWT.
   3. The UI passes only the **handle** to the agent with each chat request.
   4. The agent calls the API with its own machine token (`Authorization: Bearer`, who is calling) and the handle
      (`X-Agent-Grant`, for whom and for what). The backend resolves the handle by its hash, checks expiry, revocation and that
      the caller is the agent client the grant was issued to, and builds "employee X acting through agent Y".
   5. The employee can revoke a grant at once; **logout and a role change revoke the employee's grants**; each employee may hold
      only a small number of active grants (10 by default, adjustable, then 429).
4. **Enforcement by the backend.** For an agent-origin request the effective permission is the employee's roles in the grant
   **intersected** with the operations the grant allows (decision 6). This is a check separate from the role hierarchy
   (ADR-0006 is unchanged), implemented as a filter after the bearer-token filter plus a default-deny authorization manager. A
   request denied by it answers with the statuses in ADR-0008, including the code that tells the UI it was "not permitted via
   the assistant". The agent's tool allowlist (decision 8) is the first line of defence; this is the line that holds if the agent
   is compromised or prompt-injected.

**Handling rules for the handle.** The handle is a bearer secret for its lifetime. It is never logged (the grant response masks it
in `toString`, because Spring MVC logs response bodies at DEBUG, which the spike's log-leakage test caught), never placed in a
prompt, and the `X-Agent-Grant` header is redacted in every log, trace and access log. Deployed profiles keep debug logging of
`org.springframework.web` off. Only its hash is stored. The store must be shared and durable across API tasks (a database table
created by a Flyway migration, expired rows cleaned up) and read from the primary; if the store fails, the request is refused
with 503 and `Retry-After`, never allowed.

**Why this is not "the agent asserts the employee".** A grant is not the agent saying who the user is (alternative rejected
below). The identity comes from a backend record created by a call that carried the employee's verified token, and the grant is
bound to the agent's own credential, so neither a compromised agent nor a stolen handle alone can name a different employee.

**An identity provider alone does not provide delegation.** OIDC, including Cognito, gives a verified employee identity and
tokens. It does not define who is acting for whom, how the agent's authority is narrowed, or how the backend refuses a write that
arrives through the agent. Cognito has **no RFC 8693 token exchange** (checked against its documentation on 2026-10-25 and
confirmed in the spike), so the delegation is ours to design and test whichever issuer is used. The grant, the allowlist and the
backend enforcement above are that design.

**Issuer path.** *(Amendment 9; this replaces "first an issuer we run ourselves, later Amazon Cognito".)* Amazon Cognito for the
employee login from the first deployed release (ADR-0009). We run no issuer and hold no signing key. The backend validates tokens
against Cognito's metadata and keys.

**Local development.** In the explicit `local` profile security is off, there is no identity and no grant is needed
(ADR-0009 inverts the default so that no deployed profile can run this way). The stage-1 role-by-tool tests run with security
enabled, using test-signed employee tokens and grants inserted directly.

### 2. The agent's own credential carries no data authority

The agent holds a **machine credential that carries no authority** *(amendment 9; previously "holds no standing credential")*:
a separate Cognito app client (confidential, client-credentials grant only, one scope that names the agent and no PetClinic data,
no login flows). Its token has no user claims and no groups, and the API turns it into a principal with **zero authorities**, so
on its own it receives 403 on every endpoint, the lookup included. What the agent reads with is borrowed per request: the
delegation grant created by the employee through the UI (decision 1). Neither secret is enough alone: the machine token
without a handle is refused, and the handle without the machine token is refused.

Its secrets are the client secret (in Secrets Manager; the agent caches the machine token until it nears expiry, since Cognito
bills each token request) and, for a provider that needs one, the LLM API key (with Amazon Bedrock the agent calls the
model with its task role and holds no model key, ADR-0010). The machine identity is **not** placed in the role hierarchy and **ADR-0006 is
unchanged**. No new authority role is introduced for the agent.

### 3. The agent never writes

The agent has no write tools. When the model decides a change is needed, the agent returns
a **proposal** under the closed contract in decision 4. The UI:

1. fetches the current record fresh from the API,
2. renders the exact before and after to the employee,
3. on Confirm, itself calls the REST API with the employee's own token (not the agent's
   grant and machine token) and exactly the payload that was displayed.

The backend authenticates, authorizes and validates that call like any other client write.
The model's output is treated as untrusted input throughout (for example, the 10-digit
telephone rule from PC004 is re-applied by the backend).

### 4. A proposal is a closed contract, not free-form REST

The agent may not return an arbitrary endpoint, HTTP method, header or unrestricted JSON
body. A proposal is a small, named **operation** with a fixed shape, drawn from the
**registry** of operations. In this ADR the registry is not a separate artifact: it is the
set of operation definitions in the authoritative schema,
`contracts/ai-proposals/proposal.schema.json` (see "One authoritative contract" below),
defined once and shared by the agent and the UI. The UI, not the model, decides which
request an operation turns into.

**The registry's first and only entry is one operation.** The operation and its shape are
decided here; the schema file that holds it is created with the agent (no later than the
start of stage 2, the first stage in which a proposal exists, since the stage-1 agent only
reads).

```json
{
  "operation": "UPDATE_OWNER_TELEPHONE",
  "ownerId": 1,
  "telephone": "6085551023"
}
```

| Field | Rule |
|---|---|
| `operation` | Must equal a registered operation name; anything else is rejected |
| `ownerId` | Integer, the id of an owner the employee could already read |
| `telephone` | Exactly 10 digits (the same rule the backend applies) |
| any other field | Rejected: the schema is closed (`additionalProperties: false`) |

There is no URL, method, header, query string or free-text field in a proposal. Any
explanation the model offers for the employee is display-only text in the assistant message,
never part of the contract and never sent to the API.

**How the UI turns it into a request** is fixed, per operation, in UI code:

1. `GET /api/owners/{ownerId}` for the current record (the "before").
2. Build the "after" by copying that record and replacing only `telephone`.
3. On Confirm, re-fetch and compare (decision 5; this is the fallback, replaced by the
   `If-Match` precondition once optimistic concurrency lands), then
   `PUT /api/owners/{ownerId}` with that full record, so the model cannot alter any other
   field (the update endpoint replaces the whole record).

The update answers **204 No Content**, which the controller tests assert and `openapi.yml`
documents (corrected from a 200 with an `Owner` body in PC010, before the TypeScript types
are generated; the controller no longer builds a body). The UI must therefore not rely on
the response body: after a confirmed write it re-fetches the owner to show the result (the
same `GET` used for the comparison in decision 5 is a candidate to reuse).

**Validation happens at every hop, and the proposal is never trusted:**

- The agent validates the model's output against the schema before returning it, and
  discards anything that does not match.
- The UI validates it again on receipt; a proposal that fails is shown as "the assistant
  produced an invalid proposal" and nothing is executed.
- The backend validates the final request as for any client (bean validation, `@PreAuthorize`).

**One authoritative contract.** *(Amendments 2 and 7.)* The platform maintains one
authoritative, language-neutral AI-proposal schema and a shared collection of valid and
invalid contract examples. Three components touch it, in two languages, with different
responsibilities:

| Component | Relation to the contract |
|---|---|
| Agent (Java) | Validates **complete proposals** against the schema before returning them |
| UI (TypeScript) | Validates **complete proposals** against the schema on receipt, then renders them and decides the REST behaviour in its own trusted code |
| Backend (Java) | Does **not** validate proposals. It validates only the operation metadata it consumes, the `X-AI-Operation` header value against the operation names (decision 9), and it continues to authorize and validate business writes independently, as for any client |

None of them holds its own hand-kept copy of the contract. So:

1. **A single schema is the source of truth**, kept outside any one module in a neutral,
   version-controlled directory, `contracts/ai-proposals/` at the repository root, as a
   closed JSON Schema (`additionalProperties: false`, one entry per operation, discriminated
   by `operation`). Nothing else defines what a proposal is.
2. **Shared examples are the contract tests.** A second file sits next to the schema: valid
   proposals, and invalid ones with the reason (unknown operation, extra field, missing
   field, 9- and 11-digit telephone, non-integer id, a URL or method smuggled in). For each
   valid proposal it also records the request the UI is expected to build (method, path,
   which single field changes), which pins "the UI decides the request" in a testable form.
   That expectation lives only here, as test data, and never in the schema (see the boundary
   rule below).
3. **The agent and the UI run the examples in their own test suites and must agree.** The
   agent runs them in Java, the UI in TypeScript. A proposal accepted by one side and
   rejected by the other fails a build. Types may be generated from the schema where that
   helps (the UI already generates API types from `openapi.yml`), but generated types do
   not validate at runtime, so each side still has a runtime validator, and the examples are
   what prove the validators agree.
4. **The backend's list of operation names comes from the same schema**, or is checked
   against it by a test, so adding an operation cannot leave the audit header validation
   behind. That test covers the operation names only; the backend's suite does not run
   the full proposal examples, because the backend never receives a proposal.
5. **CI enforces the pairing.** The monorepo runs every module's tests on every pull request
   (deliberately no path filters; see the comments in `.github/workflows/backend-ci.yml`), so
   a schema change that is not followed by the consumers
   fails the build, not a later integration.

**The contract in one sentence.** The schema defines the permitted proposal data; trusted UI
code, not the model and not the schema, determines the REST behaviour.

**The directory holds exactly two files to start with** *(Amendment 7)*:

| File | Holds |
|---|---|
| `contracts/ai-proposals/proposal.schema.json` | The valid proposal structure: the allowed operation names, the required fields of each, and the validation rules (closed object, types, the 10-digit telephone pattern). It names no endpoint, path, URL or HTTP method |
| `contracts/ai-proposals/examples.json` | Valid and invalid proposals, each with a short description, and for every valid proposal the expected UI behaviour (the request it must build and the single field that changes) |

**Boundary rule.** *(Amendment 7.)* The schema describes *what change is proposed*, never
*how it is carried out*. This preserves the boundary of this decision: the model never
decides which endpoint is called. Concretely:

- `proposal.schema.json` contains no endpoint, path, URL, HTTP method, header or request
  template, and no field that could carry one. Because the object is closed, a proposal that
  includes one is invalid (the examples include such a case).
- The mapping from an operation to its `GET` and `PUT` exists in exactly one place in
  production code: the UI's per-operation handler (decision 4, "How the UI turns it into a
  request"). It is code, reviewed like code, not data.
- The expected-request entries in `examples.json` are **test data**. The UI, the agent and
  the backend never read `examples.json` at runtime, and nothing builds a request from it. It
  is read only by the test suites, which assert that the UI's handler produces what the
  example says. If the file ever drove requests, an edit to data would become an edit to
  behaviour, and the schema's boundary would be bypassed through the examples.
- Adding an operation therefore changes three things in review together: the schema entry,
  the UI handler, and the example that pins the handler's output.

Two files are enough while there is one operation. When more operations are added, whether
they justify separate schemas or additional files is decided then, not now. The format is a
standalone JSON Schema in this directory, not a component of the agent's OpenAPI spec, so
the backend, which must not depend on the agent module, can read it too.

**Scope limits.** *(Amendment 7.)* Each AI-generated proposal is limited to **one
operation, one record and one resource**. Each operation requires its own employee
confirmation: nothing is approved in bulk or by implication. Under this ADR, batch
operations, deletes (decision 8) and multi-resource changes are **prohibited**.

**Every new operation requires all of the following:**

1. An entry in the authoritative proposal schema.
2. Valid and invalid examples in the shared contract tests.
3. A fixed UI-to-API mapping and a confirmation renderer (the mapping is code, per the
   boundary rule above).
4. Tests covering valid proposals, malformed proposals, unknown operations, unexpected
   fields, unauthorized employees, and successful confirmation.
5. Independent backend authorization and business validation: the operation uses an
   existing endpoint and its existing `@PreAuthorize` and validation rules, and gets no
   special treatment because it came from the assistant.

**When an ADR amendment or a new ADR is required.** A routine operation that conforms to
the constraints in this ADR does not need an amendment: the five requirements above, checked
in the pull request that adds it, are the control. An amendment to this ADR, or a new ADR,
is required when an operation introduces any of:

- destructive behaviour (a delete or an irreversible change);
- batch processing;
- changes to more than one resource;
- autonomous writes (a write without a fresh employee confirmation);
- materially different authorization or approval requirements (for example a role other
  than the one already guarding the endpoint, or an approver other than the requesting
  employee).

The first three are prohibited as written, so allowing one is a change to this decision, not
an addition to it.

### 5. Protect against stale data: confirm-time check as a fallback, optimistic concurrency as a production gate

**The problem.** The owner update is a full replace and the backend does not check what the
client last saw (no `@Version`, no `If-Match`). If Employee A reviews a proposal, Employee B
then changes the same owner, and A confirms, A's PUT silently restores the fields B changed,
including fields the proposal never meant to touch. Copying the fetched record (decision 4)
bounds the model, but it also makes this lost update possible, and the existing Edit Owner
page already has the same exposure. (The spec declares `ETag` response headers, but nothing
in the backend sends one.)

**Stage 2 fallback (decided): a confirm-time check in the UI only, with no backend
change.** It exists so the portfolio demonstration is not blocked on the backend work, and
it is **not** the production answer. On Confirm, the UI fetches the owner again and compares
all editable fields (`firstName`, `lastName`, `address`, `city`, `telephone`) with the
"before" the employee reviewed:

- If they are identical, the UI sends the PUT.
- If any differ, the UI sends nothing, tells the employee the owner changed since they opened
  it, and re-renders the proposal against the current values for a fresh review.

This shrinks the race from the whole review time to the interval between this second fetch
and the PUT, which is milliseconds. **That residual window is accepted as a deliberate
trade-off for the portfolio demonstration only**: it keeps the change minimal (no schema,
API or backend-test impact), and in that interval the last write wins. It is not
eliminated, and the system must not be presented as production-ready while it is the only
protection. *(Amendment 3: this was previously "accepted for the portfolio scope" with
optimistic concurrency as a later option; it is now a gate.)*

**Required before production-ready: optimistic concurrency with `@Version` and
`ETag` / `If-Match`.** Its own PR, scheduled after the stage-2 demonstration and before any
production-ready claim:

- **Scope:** every resource that has an update or delete endpoint (owners, pets, visits,
  vets, specialties, pet types), because the same lost update exists on each. Owners come
  first, since they are the AI write path and the Edit Owner page.
- **Storage:** a `@Version` column on each entity, added to every database schema (h2,
  hsqldb, mysql, postgres) and seed script. The version is exposed as a strong `ETag`
  (the quoted version) on `GET /{resource}/{id}` and returned on a successful update.
- **Preconditions:** `PUT` and `DELETE` require `If-Match`. A stale value answers
  `412 Precondition Failed`, a missing one `428 Precondition Required`, both as
  `ProblemDetail` from `ExceptionControllerAdvice`.
- **Two checks, not one:** the controller compares the client's `If-Match` with the loaded
  entity's version (Hibernate's `@Version` alone only guards the load-to-flush interval inside
  one persistence context and knows nothing about the client's copy), and `@Version` still
  catches a concurrent commit between load and flush, mapped to 412 as well.
- **Browser access:** the controllers' `@CrossOrigin(exposedHeaders = "errors, content-type")`
  must also expose `ETag`, or the UI cannot read it.
- **Spec:** `openapi.yml` gains the `If-Match` header parameter and the 412 and 428
  responses, and its already-declared `ETag` response headers become true.
- **Clients:** the UI sends the version it displayed (Edit Owner page and the AI-proposal
  flow); the Postman collection and CI smoke tests are updated.
- **Result for the AI flow:** a 412 on confirm replaces the confirm-time comparison, which
  is then removed.

**Alternatives considered here:** a narrow `PATCH /api/owners/{id}/telephone` removes the
unrelated-field overwrite but not a same-field race, and adds API surface; a body-hash
`ShallowEtagHeaderFilter` cannot gate a write because the ETag is computed after the handler
has run.

### 6. The agent-origin ceiling is a default-deny allowlist, separate from the roles

Requests that arrive via the agent are capped by a separate, restrictive check. It cannot be expressed in the role hierarchy,
which only adds authority (`hasRole` is satisfied by holding a role or one above it). It is keyed on the **principal type and
the grant** and can only deny. *(Amendment 9; previously keyed on the `act` claim.)*

- A request from the agent's machine identity **without a grant** is denied everywhere. **Status rule** *(resolves a
  401-versus-403 ambiguity found in the independent review, 2026-10-29)*: a valid machine token with **no handle at all**
  (the `X-Agent-Grant` header absent) is an authenticated caller with no authority, so **403** ("not permitted via the
  assistant"). A **handle that is present but unusable** (empty, unknown, expired, revoked, repeated or issued to another
  client) is **401**, one answer for every cause, which tells the agent and UI to obtain a new grant. An employee token
  with a handle is 403. ADR-0008 decision 6 carries the same rows.
- A request from the agent **with a valid grant** may perform only the operations listed in that grant. Today the list is one
  entry, the owner lookup (`GET /api/agent-tools/owner-lookup`). Every other read, every write (POST, PUT, PATCH, DELETE), grant
  creation and revocation are denied, **by default, not by a list of forbidden things**. Adding an operation to the allowlist is
  a reviewed code change with its own tests.
- An **employee** token never carries a grant, and an employee token presented together with a handle is refused (403).
- The check also holds against malformed paths (`..`, `;`, `//`, encoded dots); those never reach data.

With decision 3 in force this is defence in depth: an agent-origin write is denied even if the agent were somehow made to
attempt one. Statuses are defined in ADR-0008.

### 7. Data sent to the model and state kept by the agent

- Only data the requesting employee is authorized to see may be placed in a prompt, since
  prompt content goes to an external LLM provider.
- Conversation memory, caches and retrieved results are scoped to the requesting user. No
  state is shared across employees.
- **Clinic records are never embedded in a vector store or any other index the agent searches.** *(Amendment 9; stated
  here because it follows from this rule.)* Owner, pet and visit records are read live through the REST API under the
  employee's grant. Embedding them would (1) copy personal data into a second store, (2) bypass the backend's
  per-employee authorization, because a search hit is not an authorized read, so an employee could retrieve text they
  may not read, and (3) go stale on every edit. Retrieval-augmented generation is for **reference knowledge that is the
  same for every employee** (procedures, vaccination schedules, care guides, staff how-tos). The vector store itself is a
  later decision (ADR-0014).

### 8. No delete capability

The agent's tool allowlist contains no delete operation and no write operation, and the
proposal contract (decision 4) has no delete operation. A test asserts both.

### 9. Audit the AI-assisted operation (audit information, not verified evidence)

The backend records, as a structured audit event, **every owner write** (`POST`, `PUT`, `DELETE`), and marks
each one server-side as carrying an AI-assisted claim or not *(decided by the owner, 2026-10-29)*. A write
without the AI headers gets the same event with the `claimed*` fields absent, so writes made through the assistant
can be compared against a baseline of all owner writes, and a claimed proposal the agent never issued, or an
assistant proposal with no matching write, stands out. The scope is owners only; pets and visits join when the AI
write path does. Today the backend has no audit logging at all (only default Spring logging), so this is new.

**Two different things, kept apart.** *(Amendment 4.)*

- **Audit information** is what the MVP produces: structured log lines that help the team
  see what happened, troubleshoot, spot anomalies and review how the assistant is used. It
  is recorded by the system that acted, can be altered or lost by anyone who controls that
  system or its log storage, and part of it is supplied by a browser.
- **Independently verified evidence** is a record whose authenticity does not depend on
  trusting the component being audited: it proves that this employee was shown exactly this
  proposal and confirmed it. The MVP does **not** produce this and does not claim to.

The MVP therefore keeps structured logging, and it is described everywhere as an *audit
record*. It is never described as an approval history, an approval trail, a tamper-resistant
log, or proof of consent.

**Event contents (minimum), and who supplies each field:**

| Field | Example | Supplied by | Trust |
|---|---|---|---|
| `employee` | `jsmith` (the authenticated username, never the password or header) | Backend, from the security context | Server-derived |
| `target` | `owner:123` | Backend, from the request path | Server-derived |
| `outcome` | `SUCCESS`, or `FAILURE` with a category (`FORBIDDEN`, `NOT_FOUND`, `INVALID`, `ERROR`) | Backend, from the response status | Server-derived |
| `timestamp` | ISO-8601 UTC | Backend clock | Server-derived |
| `grantId` | The id of the delegation grant, on every agent-origin request and on grant creation, revocation and refusal (never the handle) *(amendment 9)* | Backend, from the grant record | Server-derived |
| `claimedSource` | `AI_ASSISTED` | Request header sent by the UI | **Client-asserted** |
| `claimedOperation` | `UPDATE_OWNER_TELEPHONE` (an operation name from the schema, decision 4) | Request header sent by the UI | **Client-asserted** |
| `claimedProposalId` | UUID | Request header sent by the UI, issued by the agent | **Client-asserted** |

**Naming rule:** every field whose value comes from the browser is prefixed `claimed`, and
no server-derived field is. Anyone reading a log line can tell what the system established
from what it was told.

- **Request headers:** `X-AI-Operation` (an operation name from the schema) and
  `X-AI-Proposal-Id` (a UUID). Both are validated against the schema's operation names (see
  decision 4, item 4) and the UUID format before use; a value that fails
  validation is never logged raw (it would allow log injection) and is recorded as an
  invalid claim, with the business request still decided by authorization alone.
- **What is not recorded:** no owner record, no old or new values, no telephone number, no
  request body. The operation name already says which field the change concerns. The
  employee's identifier is personal data too, so the audit stream is access-controlled like
  other logs.
- **Failures are audited as well as successes,** including a 403, so the event is emitted
  around the controller (a filter or interceptor reading the final status), not inside the
  method body that `@PreAuthorize` may never reach. Every field in the table is available to
  such a filter: the principal, the path, the validated headers and the final status. A
  list of the fields that actually changed is deliberately not part of the minimum event,
  because it would need the stored record and so an emitter inside the service layer; add it
  only if a need appears.
- **Where it goes (MVP):** a dedicated logger category, one structured (JSON) line per event,
  shipped to CloudWatch Logs with its own retention. A persistent, queryable audit table is a
  later option if durable history is needed.
- **Log integrity is not provided.** Nothing signs, chains or write-once-protects these
  lines. Anyone who can write to or delete from the log group, or who controls the
  application, can add, change or remove events, and an outage can drop them. Restricting
  who can change the log group (IAM) and its retention reduce that risk; they do not
  remove it.
- **Corroboration from the agent:** when the agent issues a proposal it logs its own event
  (`proposalId`, `employee`, `operation`, `target`, timestamp; no values). The backend's
  `claimedProposalId` can then be matched to it. The agent's record is made server-side, so
  it is not browser-controlled, but it is the same kind of log and carries the same
  integrity limits.

**What this does and does not establish.**

| Question | Answer from the MVP audit record |
|---|---|
| Which authenticated employee made this write, to which target, when, with what outcome? | Yes, the backend derived those from the request and its own clock. Subject to the integrity limits above |
| Was this write made through the assistant? | Only as a *claim*: a modified client could omit the headers, or attach them to a write the assistant never proposed, and the backend cannot tell |
| Was this exact proposal displayed to the employee? | No |
| Did this employee confirm it? | No |
| Has the record been altered since it was written? | Not detectable |

**Appropriate uses:** troubleshooting, usage and error metrics, reviewing assistant
behaviour, and spotting anomalies such as a claimed proposal the agent never issued.
**Not appropriate:** settling a dispute about who agreed to what, or any compliance claim
that depends on an approval history. Authorization is not affected by the claim either
way: an employee who falsely claims "AI-assisted" could have made the same write directly.

**Independently verified evidence, if it is ever required** (for example in a regulated
setting), needs server-side proposal and confirmation records: the agent persists each
proposal, the backend issues a one-time confirmation bound to the employee, proposal id and
exact payload, and a write is accepted only with that confirmation; and the records
themselves need integrity protection (append-only storage, hashing or signing, restricted
write access). This is the verified-evidence trigger of the stage-3 work in the staged-delivery
table, and it applies even though the UI executes the write: the UI would still execute the
write (decision 3), but the backend would verify the confirmation instead of trusting a
header. Until that exists, no document, screen or report may call the audit log an
approval history or tamper-resistant.

**Implementation notes:** no CORS change is needed (`@CrossOrigin` allows all request
headers by default), but check this if CORS configuration is made global or restrictive; the
headers must be sent only on the AI-confirmed write, not on ordinary Edit Owner requests.

## Implementation checks from the independent review (2026-10-29)

Three independent reviews approved the architecture of ADR-0007, ADR-0008 and ADR-0009. These are implementation and test
requirements, not design changes, and they add no new mechanism.

1. **Logout when revocation fails.** Logout never depends on revocation succeeding. The UI calls the revocation endpoint
   with the employee's own token once, with a short timeout (⚠️ a few seconds), then always discards the in-memory token and
   ends the Cognito session, whatever the outcome. If the call failed, the employee's grants stay valid until their own
   expiry (at most 5 minutes, default 2), which is the accepted bound; the failure is logged with the grant id (never the
   handle) so it is visible. There is no retry loop afterwards, because the token needed to retry has been discarded.
   Tests: with the revocation call failing (network error, 5xx, timeout) logout still discards the token and ends the
   session and does not hang; after a successful revocation the handle answers 401; after a failed one the grant stops
   working at its expiry (a controlled clock); neither a handle nor a token appears in any log line.
2. **Cognito group changes and grant revocation.** (!) Cognito has no synchronous hook that fires when an administrator
   changes a group or disables a user (a pre token generation trigger runs only when tokens are issued); verify in
   implementation. So revocation on a group change is **not automatic**, and the design does not pretend it is:
   (a) the exposure is bounded by the grant's lifetime (at most 5 minutes) and by the employee token's (ADR-0009, 15
   minutes); (b) the runbook step for removing a group or disabling an employee includes revoking that employee's grants,
   by an operator-run revoke-by-subject (⚠️ its form, a small admin command or a database statement, is settled when the
   grant store is built), followed by a check that no active grant remains; (c) automation (a CloudTrail management event
   for the group change delivered through EventBridge to a revocation call) is possible, optional and not built unless the
   owner asks (backlog B-088). Logout revocation is separate and is automatic (item 1).
3. **The machine token cannot act as an employee.** In the real-HTTP security tests: the agent's machine token alone gets
   403 on every employee endpoint (every method that carries `@PreAuthorize`) and on the grant creation endpoint; a token
   whose `client_id` is the agent's client is refused by grant creation even if test code gives it group claims, because
   creation accepts only tokens issued to the employee SPA client; the grant is bound to the agent client and refuses another
   client's token; and no path turns a machine token into a principal with a role.
4. **The 401-versus-403 rule for a machine token** is stated in decision 6 and in ADR-0008 decision 6, and each row is a test.

## Production-readiness gates

The system is described as production-ready only when all of these hold. They are listed
here so the portfolio demonstration cannot be mistaken for a production design.

1. **Token-based authentication with delegation** (decision 1): no raw credentials through
   the agent, backend verification, and the grant-based default-deny cap (amendment 9).
2. **Optimistic concurrency** (decision 5): `@Version` and `ETag` / `If-Match` on every
   updatable resource.
3. **Nothing relies on the stage-2 fallbacks**: the confirm-time comparison is removed.
4. **The audit record is not oversold**: either the records are independently verifiable
   (decision 9, stage 3), or every description of them says "audit record" and states that
   the AI-assisted mark is a browser claim and the log is not tamper-resistant.

## Staged delivery

| Stage | Scope | Done when |
|---|---|---|
| 1. Read-only agent | Authorized read tools only; every call made under a delegation grant (decision 1), which needs the login and the grant store to exist first; no write tool | A role-by-tool test matrix passes: a `VET_ADMIN` is denied owner data via the agent, an `OWNER_ADMIN` is served, and no tool maps to a write endpoint. Test users cover `ROLE_ADMIN` alone and `ROLE_VET_ADMIN` alone, which the seed data does not |
| 2. AI-proposed write | One operation from the closed contract: `UPDATE_OWNER_TELEPHONE`; UI shows the diff and executes it; a structured audit event is emitted for the write (decision 9) | The exact displayed payload is what is sent; unknown or malformed proposals are rejected at the agent and the UI, and the shared contract examples pass in the agent and UI suites (the backend's suite checks only that its operation names match the schema); a changed owner at confirm time blocks the write and re-renders the proposal; the backend rejects an invalid or unauthorized payload |
| 3. Stronger guarantees (optional) | Server-side proposal and confirmation records, with proposal expiry and replay protection; needed for either of the two reasons below | Revisit only if one of the two triggers applies |
| Gate (not a stage) | Optimistic concurrency on every updatable resource (decision 5) and token-based authentication (decision 1) | Both exist before the system is called production-ready |

**Why stage 3 exists: two separate triggers.** *(Amendment 6.)* Server-side proposal and
confirmation records are not one requirement with one reason. Either trigger is enough, and
they are independent of each other:

| Trigger | The question it answers | Applies when | Does it apply while the UI executes the write? |
|---|---|---|---|
| **Execution integrity** | Is the thing being executed exactly what the human approved? | Any component other than the human's own client executes a write (the agent, a queue, a job) | No. The employee's own client sends the displayed payload with their own token, and the backend authorizes it as them |
| **Verified evidence** | Can we prove this employee was shown this proposal and confirmed it? | Anyone needs that proof (a regulated setting, a dispute, a compliance requirement), regardless of who executes | **Yes.** The backend cannot verify what a browser says it displayed, so the audit record (decision 9) is information, not evidence, however the write is executed |

Where the same records are built, they serve both. Expiry and replay protection belong to
the confirmations themselves and are needed under either trigger. Stage 2 as designed
triggers neither: the UI executes, and nobody has yet required proof of approval. If the
second trigger appears, that is a requirement change, not an agent-execution change.

## Alternatives considered

- **Agent service account with a global read-only role.** Rejected: it is the confused-deputy
  problem; every employee gains the agent's read reach.
- **Agent authenticates as itself and sends a "user" header.** Rejected: the backend would
  trust the agent's assertion about who the user is, which recreates the same flaw one hop
  later.
- **Each component keeps its own definition of the proposal** (a Java class in the agent, a
  TypeScript type in the UI, a list of names in the backend). Rejected (amendment 2): the
  copies drift silently, and the failure shows up as a valid proposal the UI refuses or, worse,
  an invalid one a component accepts. One schema and shared examples make drift a build
  failure.
- **The agent returns a ready-made request (endpoint, method, body).** Rejected: the model
  would choose what the UI sends, so injected text could steer the UI at any endpoint the
  employee can reach. A closed set of operations in the schema bounds the worst case to one
  named change that the employee reviews.
- **Agent executes confirmed writes (replaying the approved payload).** Rejected for now: it
  needs write-capable agent credentials and server-side proposal integrity (approval records,
  replay protection, expiry, the execution-integrity trigger). Having the UI execute the
  write avoids all of that and keeps the agent write-incapable by construction. It does not
  by itself provide verified evidence of approval; that is the separate trigger described
  under staged delivery.
- **Forward the employee's password or Basic header through the agent.** Rejected (amendment
  1): the agent would handle a long-lived, fully privileged secret that works everywhere, and
  every log line, prompt and crash dump becomes a place it can leak from.
- **The agent performs the token exchange** (the original wording of amendment 1). Rejected
  (amendment 8): the agent would have to receive the employee's write-capable token to
  exchange it, so it would hold a token that could write, however briefly, and "the agent
  cannot write" would depend on its behaviour instead of on the design. The UI performs the
  exchange so the agent only ever sees the attenuated token. *(Superseded in mechanism by amendment 9: the UI now
  creates a grant instead of exchanging a token; the reasoning against the agent doing it still holds.)*
- **Pass the employee's own access token straight through to the API.** Rejected: it is
  short-lived, but it carries the employee's full authority, writes included, so the agent
  would no longer be write-incapable by construction. The token must be attenuated first.
- **Rely on OIDC or Cognito to solve delegation.** Rejected as insufficient (amendment 1): an
  identity provider authenticates the employee; it does not narrow the agent's authority or
  make the backend refuse writes that arrive through the agent.
- **The agent asserts which employee it acts for** (its own Cognito machine token plus an employee id in a header; "Option 1a" in
  the analysis). Rejected: the backend would trust the agent's claim, so a compromised or prompt-injected agent could name any
  employee. This is the flaw a grant avoids, because the identity comes from a backend record created by an employee-authenticated
  call and bound to the agent's own credential.
- **A delegated JWT with an `act` claim, signed with a key we control** (an exchange inside the API signing with an AWS KMS
  asymmetric key and publishing a JWKS; "Option 2a"). Rejected for now (amendment 9): it is the closest to this ADR's original text
  and keeps standard JWT validation, but the API would trust two issuers and the key and its rotation become ours, for the same
  ceiling. The spike found the grant meets every requirement with about 200 lines of security-critical code and no key, and a
  grant can be revoked at once and be shorter than Cognito's 5 minute minimum, which a JWT cannot. Reopen if a second service must
  validate the delegation (see revisit-if).
- **A Cognito second app client with a pre token generation trigger adding `act`** ("Option 2b"). Not tested: it is bound by
  Cognito's 5 minute minimum token life, cannot be revoked, and was not needed once the grant passed.
- **A self-run identity provider with native RFC 8693 exchange** (Spring Authorization Server, Keycloak; "Option 3"). Rejected:
  we would own keys, accounts, lockout and upgrades (ADR-0009); Keycloak's exchange was not confirmed to produce the `act` claim.
- **The UI executes the agent's read calls with the employee's own token** ("Option 1c"). Rejected: it changes ADR-0002 and the
  rule that the agent reaches PetClinic through REST, puts every tool call through the browser, cannot support server-side
  pipelines such as Release 4's plan generation, and lets a user forge tool results.
- **A read-only `ROLE_AI_ASSISTANT` in the hierarchy.** Rejected: it adds authority, so it
  cannot act as a ceiling, and with on-behalf-of calls the agent needs no authority of its
  own.

## Consequences

**Positive:**

- The agent can never see or change more than the employee behind the request, and a
  prompt-injected agent is bounded by the same rule.
- No change to the existing 36 `@PreAuthorize` checks, the role hierarchy or the seed roles.
- The agent holds no write capability in any stage, so "AI writes require human
  confirmation" is enforced structurally.

**Negative / trade-offs accepted:**

- The platform needs Cognito login, a resource server and a grant store (a database table) before the agent can make any call,
  so the login and grant work is a prerequisite for the agent stages, not something that can be deferred past them. There is
  no signing key or second issuer of ours.
- **Amendment 9 trade-offs.** We own roughly 200 lines of security-critical code (a filter, a default-deny authorization manager
  and the grant service) instead of relying on a standard token exchange, so its attack tests (expired, revoked, missing,
  mismatched, impersonation, permission limits, store outage, log leakage) are ported to production and run in CI, including over
  real HTTP. Every agent call costs a grant lookup, so the store must be durable, shared and read from the primary, and its
  failure refuses the request (503). The delegation is not a standard credential: only our API can honour it, so a second service
  validating it would have to call the API or share the store.
- **Residual risk: role snapshot.** The grant carries the employee's roles as of creation. A role removed afterwards remains
  effective for the grant's lifetime (at most 5 minutes, default 2) unless the grant is revoked; the employee token it was created
  from has the same lag (ADR-0009). Bounded by the read-only single-endpoint allowlist and the lifetime; reduced by revoking
  grants on logout and on role change.
- **Residual risk: a compromised agent** can replay a live handle for its lifetime, within the allowlist (one read endpoint) and
  the per-employee cap; the machine secret is rotated on suspicion.
- Moving the API from HTTP Basic to token validation touches every client, including the
  existing UI, the Postman collection and the CI smoke tests.
- Until a grant exists there is no way to run the stage-1 agent against a secured
  backend, so early agent development runs in the `local` profile with security disabled (no identity).
  [ADR-0009](0009-login-and-authentication-mechanism.md) specifies a test-only way to
  produce employee tokens (locally signed, in test code only) and grants are inserted directly, so the backend's cap and the
  stage-1 role-by-tool matrix can be tested before the login flow exists.
- The contract lives in a shared directory and a change to it must update the agent and the
  UI, and the backend when an operation name changes, in the same pull request, which is a
  deliberate coupling.
- The UI needs a proposal renderer and confirm handler per write operation, and a `GET` at
  proposal time plus another at confirmation time.
- Until optimistic concurrency exists, a lost update is still possible in the milliseconds
  between the confirm-time fetch and the PUT (decision 5). Accepted for the portfolio
  demonstration only; it blocks any production-ready claim.
- Optimistic concurrency touches every updatable resource's schema in four database
  dialects, the OpenAPI spec, the UI and the CI tests, so it is a sizeable PR of its own.
- A 403 from the backend surfaces in the assistant as "not permitted", so the agent and UI
  need clear wording for it.

## Security implications

- **Authentication:** employee passwords go only to the token issuer, over TLS; the agent
  and the API handle short-lived signed tokens. Tokens are never logged or placed in prompts.
- **Delegation:** the agent receives only an opaque grant handle (read scope, at most 5 minutes, revocable) from the UI, never
  the employee's token or identity, and the backend, not the agent, enforces the cap with a default-deny allowlist. There is no
  signing key of ours. The agent's machine client secret is in Secrets Manager; on its own it carries no authority. The handle
  is a bearer secret, hashed at rest, redacted in logs and never put in a prompt.
- **Authorization:** enforced by the backend with the employee's roles; the agent's
  restrictions only narrow.
- **Secrets:** employee credentials and any LLM API key never reach logs, prompts, images or
  repository config. A provider key would live in Secrets Manager; with Amazon Bedrock there is none (task role,
  ADR-0010).
- **Data exposure:** prompt content leaves the system for the LLM provider, hence decision 7.
- **Prompt injection:** cannot escalate beyond the requesting employee's rights, and cannot
  cause a write because the agent has no write tool.

## Assumptions to confirm

- Decided (2026-10-26): Cognito is the issuer from the first deployed release, and delegation is a grant, not a token exchange
  (amendment 9). The employee token's lifetime and claims are ADR-0009's.
- Accepted by the owner (2026-10-29) as **defaults, adjustable** (configuration values, changed without an amendment): lifetime
  at most 5 minutes with a default of 2, at most 10 active grants per employee (then 429), the header name `X-Agent-Grant`
  and the handle prefix `pcg_` (fixed before the first handle is generated, and redacted in logs under that name). Revisit the
  lifetime and cap when the first agent request is tested end to end, and together with the per-message or per-conversation
  question below.
- ⚠️ The endpoint paths `POST /api/agent-grants`, `DELETE /api/agent-grants/{id}` and `GET /api/agent-tools/owner-lookup`
  are proposals, confirmed when their `openapi.yml` entries are written at the start of Release 2 (they are costly to change
  once the spec and the generated TypeScript types include them).
- Decided by the owner (2026-10-29): the UI creates a grant **per conversation**, not per chat message, and creates a fresh one
  when the current grant is near expiry (the lifetime stays short, so the exposure of a leaked handle is bounded by it). The
  UI passes the handle and its expiry to the agent; the agent treats an expired or revoked handle as a normal event that ends
  the turn (see Release 2), never retrying under another credential. The agent must never receive the employee's own token or
  password.
- Accepted by the owner (2026-10-29): roles are snapshotted into the grant at creation and not reloaded per call; see the
  residual risk in the consequences. Reloading the employee's current groups on every agent call was considered and
  rejected for now (a Cognito call per request, with its latency, cost, permissions and failure mode, to shorten a window
  that is already at most 5 minutes and limited to one read endpoint). Revisit with real employees (ADR-0009).
- Structured audit log lines are enough for the MVP (decision 9); a persistent audit table
  and a tamper-resistant approval trail are deferred. Decided (2026-10-29): all owner writes are
  audited, with the AI claim recorded when present (decision 9); the audit stream is access-controlled, since it now
  holds an employee identifier for every owner write.
- The header names `X-AI-Operation` and `X-AI-Proposal-Id` are proposals.
- The contract directory and its two files are decided (`contracts/ai-proposals/`,
  `proposal.schema.json` and `examples.json`); how the schema is organised once there is more
  than one operation is not.

## Revisit if

- The agent (or any component other than the employee's own client) ever needs to execute
  writes: that is the execution-integrity trigger, so add server-side approval records,
  replay protection and expiry (stage 3), and a distinct non-escalating credential.
- Anyone needs proof that an employee was shown and confirmed a proposal, whoever executes
  the write: that is the verified-evidence trigger, and it needs the same records with
  integrity protection (decision 9), even if the UI still executes.
- A fourth resource-scoped role is added: it needs its own hierarchy line (ADR-0006).
- Optimistic concurrency lands (`@Version`, `If-Match`): remove the confirm-time comparison
  and rely on 412 (decision 5).
- Anyone proposes to call the system production-ready, or to widen the AI write operations,
  before optimistic concurrency exists: that is excluded by the gate above.
- Cognito (or another identity provider) replaces the first issuer: revalidate the grant and the default-deny cap, since the
  provider authenticates the employee but does not provide delegation.
- **Cognito adds an RFC 8693 token exchange, or the platform adopts an identity provider that has one:** consider replacing the
  grant with a delegated token (the endpoint shape, allowlist and attack tests carry over; only how the delegation is minted and
  verified changes).
- **A second service must validate the delegation, or the agent must make calls the grant cannot express** (for example a
  per-conversation scope the store cannot enforce): reopen the signed-JWT alternative.
- The login and token ADR changes the token claims or lifetimes: update decision 1 here.
