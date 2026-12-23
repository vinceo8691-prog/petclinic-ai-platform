# Project Status

**Updated 2026-12-11** (the week heading was dropped; see git history for the earlier weekly versions). Update this file at the
start of each week and replace the sections below; older weeks stay in git history. The
earlier weeks are summarised under "Where we are". Release 1 is not bound to dates (owner, 2026-11-13); dates are
revisited after it ships ([roadmap.md](roadmap.md)). Sections not touched on 2026-12-11 (the
security and risk notes) were last reviewed on 2026-10-29.

> ⚠️ **Assumptions to confirm** are marked with ⚠️. The week boundaries (Monday to Sunday) are
> my assumption, not a decision. PR numbers are GitHub's own; the PCXXX prefix is our title
> convention.

## Where we are

`main` is at PR #40 and has everything below. PC008, PC009 and PC010 were merged on 2026-10-12,
PC011 to PC013 on 2026-10-14, PC014 and PC017 (docs only) in the following two weeks, and PC015 and
PC018 on 2026-12-11.

| PR | Title prefix | What it delivered | Merged |
|---|---|---|---|
| #3 | PC001 | App shell, Owners list (search, paging, page size), Add owner page, assistant panel preview, the four living docs in `docs/ui/` | 2026-10-08 |
| #4 | PC002 | Owner details, Edit owner, Delete owner; shared owner form; the 4xx retry rule | 2026-10-10 |
| #5 | PC003 | CI (backend, UI, Newman) on every PR and on `main`, root Dependabot config, PR template, `main` ruleset | 2026-10-10 |
| #13 | PC004 | Last-name sort, case-insensitive search, 10-digit telephone rule, 400 instead of 500 for bad input | 2026-10-10 |
| #14 | PC006 | ADR-0007, ADR-0002 pointer, five Mermaid UML diagrams, performance document; `system-overview.md` moved to `docs/architecture/` | 2026-10-11 |
| #15 | PC007 | Tooltip on the owners Name sort button; ADR-0007 accepted | 2026-10-11 |
| #16 | PC005 | Owner delete fix: `Pet.type` no longer cascades; `PetTypeRepositoryImpl.delete` dropped a dead `em.remove` | 2026-10-11 |
| #17 | PC009 | ADR-0007 amendments, ADR-0008 (Proposed), ADR-0009 (a placeholder then; accepted 2026-10-29), docs consistency pass | 2026-10-12 |
| #18 | PC010 | `openapi.yml` says 204 No Content (no body) for the six `PUT` and six `DELETE` endpoints; controllers return `ResponseEntity<Void>` | 2026-10-12 |
| #19 | PC008 | TypeScript API types generated from `openapi.yml` (`schema.d.ts`) with a CI freshness check; five `POST` specs corrected from `200` to `201` | 2026-10-12 |
| #20 | PC011 | Full-workflow screen analysis merged into `docs/ui/` (14 screens, build order); decisions A to H | 2026-10-14 |
| #21 | PC012 | Data-constraint failures answer `409` instead of `404`; `409` documented on all 21 write operations (decision F, backend half) | 2026-10-14 |
| #22 | PC013 | Server `detail` and field messages in the owner form; `describeWriteError` for 401 and 403 on writes (decision F, UI half) | 2026-10-14 |
| #23 | PC014 | Pet type usage counts for the delete confirmation (decision H, backend half): `PetTypeWithCounts` on `GET /pettypes` | merged (before PC017) |
| #24 | PC017 | Identity spike findings recorded in `docs/spikes/identity-spike.md` (docs only; the spike code stays on branch `feature/PC016_identity_spike`, tag `spike/identity-v1`) | 2026-10-28 |
| #35 | PC015 | Add pet, Edit pet (prefilled from the cached owner, decision A) and Delete pet (dialog states the visit count) on Owner details; pet validation; invalidation of `['owner', id]`, `['owners']` and `['pet-types']` after every pet write; Prettier config; release planning docs, ADR-0016 (Terraform) | 2026-12-11 |
| #25 to #39 | (Dependabot) | Eight dependency PRs merged (all 12 open security alerts cleared), two closed by hand; see "Backlog" | 2026-12-11 |
| #40 | PC018 | The UI formatted with Prettier; a "Check formatting" step in `ui-ci.yml`; `endOfLine: auto` for Windows checkouts | 2026-12-11 |

Also already on `main` before the PC numbering: the `ROLE_ADMIN` hierarchy (ADR-0006) and the
fix that makes a denied `@PreAuthorize` answer 403 instead of 500 (2026-10-05).

**Open or planned work**

- **Screens analysis (PC011, merged).** The full workflow analysis, including the administration
  screens, is in the four UI docs. Decided:
  A (Edit pet and Edit visit prefill from the cached owner), B (Specialties and Pet types are one
  list page each with an inline form), C (Pet types include Delete now, with a count-based
  confirmation), D (Add user waited for login; dropped 2026-10-29 because users are administered in Cognito), E (every delete dialog states what else goes), F (write errors show the server's `detail`),
  G (pet and visit actions are icons on each pet card and buttons in the Pets heading row) and H
  (pet type counts come from a separate `PetTypeWithCounts` schema on `GET /pettypes`, and pet and
  visit writes invalidate `['pet-types']`). H's backend half is PC014, below; its invalidation
  lands with the pet and visit write screens. See `docs/ui/screen-inventory.md`.
- **PC014, pet type usage counts (decision H, backend; merged as #23).** `GET /pettypes` and `GET /pettypes/{petTypeId}` return a new
  `PetTypeWithCounts` schema (`petCount`, `visitCount`); `POST` and `PUT` keep `PetType`. One
  grouped JPQL count query (`PetTypeRepository.findAllWithCounts` and `findWithCountsById`), a
  `PetTypeWithCounts` record, service and mapper methods. Tests: 238 backend (was 232), 134 UI,
  lint and build green; the real endpoint was also checked on a throwaway port (cat 4 pets and 4
  visits, a new type 0 and 0, unknown id 404). `schema.d.ts` regenerated and `PetTypeWithCounts`
  aliased in `types.ts`. No UI screen uses it yet (the Pet types screen is later), and the
  `['pet-types']` invalidation lands with the pet and visit write screens.
- **Release planning set (merged with PC015, #35):** [roadmap.md](roadmap.md) (the owner's five
  releases, `v0.1.0` to `v0.4.0` and `v1.0.0`, in 19 planned weeks that are an ordering and not a schedule, each with its acceptance test and criteria),
  [backlog.md](backlog.md) (Must, Should, Could, Later, by release), [ADR-0010](adr/0010-aws-deployment-architecture.md)
  (AWS hosting for Release 1, Proposed), [releasing.md](releasing.md) (versioning, tags, GitHub Releases), a root
  `CHANGELOG.md` and a portfolio `README.md` with screenshots. Decided 2026-10-24: one platform version, backlog
  in a file. **Found 2026-10-25: AWS App Runner, the release plan's backend candidate, is closed to new
  customers; ECS Express Mode replaces it in ADR-0010.** Decided 2026-10-25: Amplify Hosting for
  Release 1 then the UI (only) on S3 and CloudFront from Releases 4 and 5, with API routing a separate decision
  after Releases 1 to 3 (B-081); Release 2 has one owner lookup tool with conditions (B-019); region `us-east-1`, the delegation grant added to
  Release 2, the agent service is `petclinic-ai-agent`. Since then (2026-10-26 to 2026-10-29): Release 1 was to start
  2026-11-02 (missed; since 2026-11-13 it has no target date and dates are revisited after it ships); the environment runs on demand with a 50 USD monthly ceiling; Apache 2.0
  license; Terraform for infrastructure as code ([ADR-0016](adr/0016-provision-aws-with-terraform.md), accepted 2026-11-02, replacing
  the earlier CDK choice in ADR-0013); the UI-hosting move in
  [ADR-0015](adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md); the RAG corpus definition in
  [knowledge/README.md](knowledge/README.md); and **ADR-0009 (Cognito login) and ADR-0007 amendment 9 (delegation
  by grant) accepted 2026-10-29**. The agent's first operation stays `UPDATE_OWNER_TELEPHONE` (ADR-0007,
  confirmed 2026-10-25).
- **Pet screens (PC015, merged 2026-12-11).** Add, Edit and Delete pet are built; Edit pet finds the pet in the
  cached owner and calls `PUT /pets/{id}`. Because that endpoint carries no owner, the backend never checks that
  a pet belongs to the owner in the URL; this is B-053, to be fixed before any AI write tool exists. The Owners header pill
  rename (B-003) followed in PC021. Still open: the visit screens.
- `petclinic-ai-agent` is still scaffolding only; the assistant in the UI is a stub panel.

## Completed recently

Merged (two weeks ago; the week of 2026-10-26 added the release planning set, the identity spike and the
ADR decisions described under "Open or planned work" and "Security"):

- **PC008 (PR #19)** and **PC010 (PR #18):** described in the table above.
- **PC011 to PC013 (PRs #20 to #22):** the screen analysis and decisions A to H, the `409` for
  data-constraint failures, and the server `detail` and field messages in the owner form. Backend
  232 tests and UI 134 tests, lint and build green at PC013.

PC009 (PR #17, docs only) delivered:

- **ADR-0007 amended in place, eight amendments:** no raw credentials through the agent and a
  token mechanism (amendment 1); one authoritative proposal contract with shared examples
  (2, and the four refinements in 7); optimistic concurrency as a production-readiness gate
  (3); audit information versus verified evidence (4); security failures as 401 or 403 (5);
  two independent triggers for server-side approval records (6); the UI performs the token
  exchange so the agent never holds a write-capable token (8).
- **ADR-0008** (Accepted 2026-12-15, built in B-005): security failures answer 401 or 403 as `ProblemDetail`, through one
  path. The 500 defect itself was fixed on 2026-10-05.
- **ADR-0009** (a placeholder then; rewritten and **accepted 2026-10-29**): the login and
  authentication mechanism.
- **A consistency pass over all docs**, including correcting ADR-0006's stale "not fixed" note.

PC008 (PR #19) was checked at 231 backend tests and 113 UI tests, with lint and build green.

## Next tasks

In the order we agreed, one branch at a time, each merged and approved before the next:

1. **PC009, security ADR enhancements** (PR #17, docs only): merged.
2. **PC010, body-on-204 `openapi.yml` fix** (PR #18): merged. The spec says 204 No Content for
   the six update and six delete endpoints, and the controllers no longer build a body.
3. **PC008, generate the TypeScript API types** from `openapi.yml` and fix the five `POST`
   specs to 201 (PR #19): merged.
4. **Planned flow for the rest of the project ⚠️ (proposed 2026-10-11):**
   1. List the screens needed to cover the API use cases. Done 2026-10-13: see
      [ui/screen-inventory.md](ui/screen-inventory.md) (14 screens, build order and decisions A to J; I and J, the Vets list access and the visit date rule, were decided 2026-12-15).
   2. Build the screens one at a time. Write-error handling (decision F) is done (PC012 backend,
      PC013 UI), the pet type counts (decision H) are merged (PC014), and Add, Edit and Delete pet are
      merged (PC015). Next: Add and Edit visit and Delete visit, then the Vets list, the catalogs and
      vet admin.
   3. Connect the screens to the API.
   4. **Login ([ADR-0009](adr/0009-login-and-authentication-mechanism.md), accepted 2026-10-29)**, built in
      Release 1 (from 2026-11-02): Amazon Cognito's hosted login. This is the prerequisite for enabling
      security outside local development and for the agent flow, because ADR-0007 (amendments 1, 8 and 9)
      requires a delegation mechanism (a short-lived grant that the UI creates) and rules out passing
      passwords or the employee's own token through the agent.
   5. Build the AI agent with its features, evals and guardrails, in the three stages in
      ADR-0007: read-only first, then one AI-proposed write (`UPDATE_OWNER_TELEPHONE`), then
      stronger approval guarantees only if needed.
   6. Integrate UI, agent and API (UI to agent to API) and implement the confirmed-write flow.

## Blockers and risks

- **Login is built on the backend, not in the UI.** The API validates Cognito tokens and fails closed (B-005, B-086), but the UI has no login screens yet (B-006) and sends no credentials.
  This blocks any non-local deployment. The design is [ADR-0009](adr/0009-login-and-authentication-mechanism.md)
  (Cognito hosted login, PKCE, a 15-minute access token held in memory, no refresh token, fail closed in every
  deployed environment), built in Release 1. ADR-0008 (the 401/403 contract) was accepted on 2026-12-15 when B-005 built it; its grant rows were confirmed by B-018 on 2026-12-16, and only the 429 for the grant cap
  stays a proposal until B-085 builds grant creation.
- **Not production-ready, by design (ADR-0007 gates).** Four things must exist before the
  system is called production-ready: token-based authentication with delegation (no raw
  credentials through the agent), optimistic concurrency (`@Version`, `ETag` / `If-Match`) on every
  updatable resource, nothing relying on the stage-2 fallbacks, and either independently verifiable approval
  records or wording that does not oversell the audit log. Today none of them exists; the demo fallbacks are
  documented as fallbacks.
- **No JDK on the shell `PATH`.** Backend builds from the terminal need `JAVA_HOME` set (a JDK
  is at `C:\Users\vince\.jdks\openjdk-25.0.2`). IntelliJ is unaffected.
- **Known and accepted:** the paged owners query loads each owner's pets separately (about 21
  queries per 20-row page). Deliberately left alone.
- ⚠️ **Last-write-wins edits:** `PUT /owners/{id}` has no version or ETag, so two people editing
  the same owner overwrite each other silently. ADR-0007 decision 5: a confirm-time comparison is
  the demo fallback only, and `@Version` with `ETag` / `If-Match` on every updatable resource is a
  **production-readiness gate** (its own PR), which also fixes the Edit owner page.

## Important decisions

**Process**
- Work in small branches, merged one at a time. Branch order: owner UI, owner details, last-name
  sort, owner delete fix (decided 2026-10-08).
- Releases: one platform version for the three applications, tagged `vX.Y.Z` on `main` with a GitHub Release
  and a changelog entry; five releases with acceptance tests are in [roadmap.md](roadmap.md), the procedure in
  [releasing.md](releasing.md) (decided 2026-10-24; the five-release plan arrived 2026-10-25).
- PR titles start with `PCXXX`, a three-digit number counting up from PC001, followed by text you
  supply (2026-10-08).
- Every PR gets an AI review comment before the merge (decided 2026-10-09). It is a comment, not
  an approval, and starts as a manual step: Claude reviews the diff and posts the comment when
  asked. ⚠️ An automated GitHub Action is possible later, but it needs an API key stored as a repo
  secret and a third-party action, so it needs a security look first.
- ADR numbering has no gaps: the role-hierarchy ADR is now 0006 (2026-10-08). The old ADR-0006
  (pet/owner wiring) lives in `docs/architecture/` because it was a bug fix, not a decision.

**Architecture and conventions**
- Server data lives in TanStack Query; list state lives in the URL; everything else is local
  `useState`. No global store, form library or UI kit.
- Three layers per feature: plain `api/` functions, one hooks file, then components.
- Extract a shared component only after its second or third use.
- API types are generated from `openapi.yml` with `openapi-typescript` (types only, PC008) into
  `src/api/schema.d.ts`; `src/api/types.ts` gives them friendly names. Run `npm run api:generate`
  after any spec change; CI fails if the committed file is stale.

**Owner UI**
- Add owner and Edit owner are their own pages, not dialogs.
- The Assistant is a floating button at the bottom right that opens a docked right-hand panel;
  the button hides while it is open (the panel is a preview, not connected to the agent).
- Owner delete lives only on the details page, behind a confirmation dialog, never in the list.
  It is a trash icon (red outline) in the page header, and a successful delete returns to the list
  with a message.
- Ten-digit phone numbers are shown as `(608) 555-1023`; other values are shown as stored.
- Look and feel: teal palette, white card over decorative artwork, English text, art hidden on
  phones, one dog (the header mark, also the favicon).

**Backend (built in PC004)**
- `GET /v2/owners` takes `sort` (`id` | `lastName`, default `id`) and `direction` (`asc` | `desc`,
  default `asc`); last-name sorts break ties on first name, then id.
- Owner search is case-insensitive on both v1 and v2, with `%` and `_` escaped.

**Security**
- `ROLE_ADMIN` outranks `OWNER_ADMIN` and `VET_ADMIN` (ADR-0006).
- Denied authorization returns 403, not 500.
- ADR-0007 (Accepted 2026-10-11; on `main` since PR #14; amended in PC009 and again on 2026-10-26 with
  **amendment 9, accepted 2026-10-29**): the agent acts as the requesting employee, can only read, and
  never writes. No raw credentials pass through the agent; the UI asks the API for a short-lived,
  read-only delegation grant (one per conversation) and gives the agent only its opaque handle, so the
  agent never holds a token that could write. (Amazon Cognito has no token exchange, so a grant replaces the
  earlier delegated token.) A proposal is a closed contract with one shared schema and
  contract tests (one operation to start); the UI executes confirmed writes; optimistic
  concurrency is a production gate; the audit event is structured logging and is audit
  information, not verified evidence; server-side approval records have two independent
  triggers. These are designs for the agent and security milestones, not implemented now.
- ADR-0009 (Accepted 2026-10-29): employees sign in with Amazon Cognito (hosted login, PKCE); the backend
  validates the tokens and fails closed in every deployed environment; no Add user screen.
- ADR-0008 (Accepted 2026-12-15, built in B-005; PC009, amended 2026-10-26): security failures answer 401 or 403 as `ProblemDetail` through one
  path. The 500-for-denied-`@PreAuthorize` bug itself was already fixed on 2026-10-05.
- Never put credentials in `VITE_*` variables; owner data is held in memory only; only the
  assistant's open/closed preference is stored in `localStorage`.

## Backlog

Items with no date yet. **Copy this section forward each week; do not replace it.** The prioritized
backlog, with each item tied to a release, is now [backlog.md](backlog.md); the entries below are the
detailed notes behind some of those items (and the history of ones already done). New work is added to
backlog.md first.

- **Dependabot config and workflows moved to the repo root** (done in PC003, merged).
  They had sat in `spring-petclinic-rest/.github/`, which GitHub does not read. Dependabot PRs #1
  and #2 were closed unmerged on 2026-10-08 (springdoc 3.1.0 and refactor-first plugin 0.9.0 stay
  as they are). Left behind on purpose: `spring-petclinic-rest/.github/workflows/docker-build.yml`
  (the upstream Docker Hub publish; inert there, needs secrets we have not chosen, and the plan
  deploys to AWS). Delete it or replace it when the image registry is decided.
- **`mvnw` was not executable in git** (mode 100644), which would have failed `./mvnw` on the Linux
  runners. Fixed in PC003 (now 100755).
- **First Dependabot PRs triaged (#6 to #12, 2026-10-10).** Merged: the GitHub Actions bumps #6
  (`upload-artifact` 7), #7 (`checkout` 7) and #8 (`setup-node` 7), and #9 (`typescript-eslint`
  8.71.1); all checks were green. Closed and ignored: #10 (`@vitejs/plugin-react` 6) and #12
  (`typescript` 7), which fail at `npm ci` with dependency conflicts (plugin-react 6 needs a newer
  Vite than our 6.4.3; typescript-eslint 8.71.0 does not support TypeScript 7), with
  `@dependabot ignore this major version`. Closed without merging: #11 (backend Maven group of
  five: springdoc 3.1.1, `jackson-databind-nullable` 0.2.12, refactor-first plugin 0.10.0,
  `openapi-generator` plugin 7.26.0, Maven 3.10.0). Checks were green, but they are routine
  updates, not security fixes, so the backend stays on springdoc 3.1.0, refactor-first 0.9.0 and
  the generator plugin 7.25.0 for now. Dependabot can propose newer versions on its monthly run.
  Upgrading Vite and TypeScript together with typescript-eslint is a deliberate future task.
- **Update and delete endpoints documented a body that the API never sends (PC010,
  merged as #18).** `openapi.yml` documented `200` with a body for the six `PUT`
  endpoints (owners, pets, pet types, specialties, vets, visits) and the six `DELETE` endpoints,
  while the controllers answer `204 No Content` (the container dropped the body they built) and
  the tests assert 204. **Decided 2026-10-12: option A, the spec says 204**, and the scope
  includes the deletes because the comparison found the same drift there. The spec responses are
  now `204` with no body, the twelve controller methods return `ResponseEntity<Void>`, and the
  seven update tests assert an empty body instead of a JSON content type. Done as its own PR
  before PC008, because PC008 generates types from this spec. Related: the optimistic-concurrency
  work later adds an `ETag` header to these responses.
- ✅ **POST specs for pet types, visits, specialties, vets and users said `200` but the
  controllers answer `201`** (found during PC010). Fixed in PC008 as a spec-only change: `201`,
  and the meaningless `ETag` and `304` blocks dropped from those creates.
- ✅ **Show the server's field messages in the forms** (PC013, owner form). Each later form needs
  its own small wording map on top of `serverFieldErrors`; raw rules (regular expressions) are
  replaced by "<Label> is not valid."
- **PostgreSQL and MySQL are not exercised by the tests.** The owner queries use portable JPQL, but
  only H2 and HSQLDB are verified. A Testcontainers-based test would close the gap. Also consider a
  functional index on `lower(last_name)` for PostgreSQL (`LOWER()` stops the plain index being used).
- **Refuse to delete a pet type that pets still use** (future backend fix, not scheduled; added
  2026-10-11). Today `DELETE /pettypes/{id}` deletes every pet of that type and all their visits
  (`PetTypeRepositoryImpl.delete` runs the JPQL deletes), and `shouldDeletePetType` asserts that
  by deleting type 1 (cat), which four seed pets use. Wanted: if any pet references the type,
  answer an error and delete nothing; an unused type still deletes. ⚠️ Assumptions to confirm
  when it is picked up: the status is 409 Conflict with a `ProblemDetail` that says how many pets
  use it (data-integrity errors answer 409 since PC012, so the status is consistent);
  `openapi.yml` gains a 409 response; `shouldDeletePetType` and `PetTypeRestControllerV1Tests`
  change to the new rule; there is no way to force the delete (once the guard exists, the Pet types screen
  tells the user to move or remove the pets first). **Interaction with UI decision C (2026-10-13):**
  the Pet types screen ships Delete first, with a confirmation that states how many pets and visits
  will go; the guard later replaces that confirmation with the refusal message. Do it after PC005, which removed the
  `Pet.type` cascade this behaviour sits next to and dropped the `em.remove` call in
  `PetTypeRepositoryImpl.delete`; the guard replaces that method's delete-everything logic.
- ✅ **TypeScript API types are generated from `openapi.yml`** (PC008, ADR-0003). Dev
  dependency `openapi-typescript` 7.13.0 (types only, pinned); `npm run api:generate` writes the
  committed `petclinic-ui/src/api/schema.d.ts`; `types.ts` keeps the friendly names; a CI step
  regenerates and fails on `git diff`. The fetch client, hooks and `ownerValidation.ts` stay
  hand-written. Wrinkles handled in `types.ts`: `Owner.id` is optional in the spec (aliased to
  required), `Visit` has a required `petId` and an optional `date`, and `ProblemDetail` stays
  `Partial`. A Dependabot bump of `openapi-typescript` will fail the freshness check until
  someone runs `npm run api:generate` and commits the result; that failure is expected.
- ✅ Dependabot **security updates** were enabled in the GitHub repo settings (2026-10-09).
- **Dependabot triage, 2026-12-11.** Merged (each after green CI on the combined code): #34 cross-spawn, #25 undici,
  #31 vite 6.4.5, #36 react-router, #37 minimatch, eslint and typescript-eslint (the security fixes; open alerts
  went from 12 to 0), then #27 `actions/setup-java` 6, #26 Spring Boot 4.1.2 in the agent and #39 the npm
  minor and patch group. Closed without merging: #30 (TypeScript 6, a major; B-059) and #32 (the Maven group with
  Spring Boot 4.2.0 and springdoc 3.2.1; a deliberate upgrade, not a routine bump); #33 was closed by Dependabot
  itself and replaced by #39. Dependabot ignored most `@dependabot rebase` and ignore commands, so PRs were brought
  up to date with GitHub's "update branch" and `@dependabot recreate`. The `dependencies` label that
  `dependabot.yml` names did not exist in the repo (so Dependabot posted a warning on each PR); it was created in PC019.
- ✅ **UI formatting** (PC015 set up Prettier, PC018 applied it and added the CI check): `.prettierrc` has
  `singleQuote`, `semi: false`, `printWidth: 120` and `endOfLine: auto`; run `npm run format` before pushing, because
  `npm run format:check` now fails CI on unformatted files.
