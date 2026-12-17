# System Overview

Status as of 2026-10-11. This describes the system as it actually exists in the
repository today, not the target end-state — see `CLAUDE.md` for the intended
architecture and `docs/adr/` for the reasoning behind specific decisions.

## The three applications

| Application | Directory | State |
|---|---|---|
| PetClinic REST API | `spring-petclinic-rest` | Fully implemented |
| PetClinic AI Agent | `petclinic-ai-agent` | Empty Spring Boot scaffold, no endpoints or AI logic yet |
| PetClinic UI | `petclinic-ui` | App shell, Owners list (search, sort, paging), Add, Edit and Delete owner, Owner details (calls `spring-petclinic-rest`); see [docs/ui](../ui/ui-overview.md) |

`spring-petclinic-rest` is fully implemented and `petclinic-ui` covers the owner screens.
`petclinic-ai-agent` is still a buildable skeleton, so the monorepo layout and tooling are
in place before its functionality is added (see [ADR-0001](../adr/0001-use-a-monorepo.md)).

Per `CLAUDE.md`, the intended call directions once the other two are built out are:

```
petclinic-ui ──▶ spring-petclinic-rest
petclinic-ui ──▶ petclinic-ai-agent
petclinic-ai-agent ──▶ spring-petclinic-rest   (REST only — never the database)
```

Nothing currently violates this: `petclinic-ui` calls only `spring-petclinic-rest`, and
`petclinic-ai-agent` calls nothing yet. See [ADR-0002](../adr/0002-separate-ai-agent-from-ui-and-rest-api.md)
for why the agent is a separate deployable.

## PetClinic REST API (`spring-petclinic-rest`)

Spring Boot 4.1.1, Java 25, Maven. Runs on port `9966` under context path
`/petclinic/`. Maven artifact id is `petclinic-api`; the directory itself was never
renamed and is still `spring-petclinic-rest`.

### Domain model

JPA entities under `model/`:

- **Owner** (extends `Person`) — has many **Pet**s (`cascade = ALL`, eager fetch)
- **Pet** (extends `NamedEntity`) — belongs to one **Owner**, has one **PetType**
  (no cascade: a shared lookup row), has many **Visit**s (`cascade = ALL`, eager fetch)
- **Visit** — belongs to one **Pet**
- **PetType** — simple named lookup entity
- **Vet** (extends `Person`) — many-to-many with **Specialty**, eager fetch
- **Specialty** — simple named lookup entity
- **User** — has many **Role**s (`cascade = ALL`, eager fetch); backs HTTP Basic
  authentication when security is enabled

### Layering

```
Controllers (v1, v2) ──▶ Services ──▶ Repositories ──▶ JPA Entities
```

Each aggregate has its own service — `OwnerService`, `PetService`, `VisitService`,
`VetService`, `PetTypeService`, `SpecialtyService`, plus `UserService` for
authentication data. `PetService` depends on `PetTypeService` to resolve a pet's
type on save; that's the only service-to-service dependency. Controllers depend
only on the services they actually need (see the commit that split the former
`ClinicService` god object).

Repositories are Spring Data JPA interfaces (`Repository<T, Integer>`), with
hand-written overrides (`PetRepositoryImpl`, `VisitRepositoryImpl`, etc.) for
operations Spring Data can't generate — notably cascading pet/visit deletes via
raw JPQL.

### API surface

- **v1** (`rest/controller/v1`): full CRUD for owners, pets, pet types,
  specialties, vets, visits, and user creation. Response/request DTOs and the
  controller interfaces (`OwnersApi`, `PetsApi`, etc.) are generated from
  `src/main/resources/openapi.yml` via the OpenAPI Generator Maven plugin —
  controllers implement the generated interfaces rather than defining
  `@RequestMapping`s from scratch.
- **v2** (`rest/controller/v2`): currently just paginated listing —
  `GET /api/v2/owners` and `GET /api/v2/pets` — returning `Page<T>` wrapped in a
  page DTO. Not a full parallel CRUD surface. `GET /api/v2/owners` also takes `sort`
  (`id`, the default, or `lastName`) and `direction` (`asc`, the default, or `desc`); both are
  whitelisted in the spec and mapped to a `Sort` in the controller, never used as a raw
  property name. A last-name sort ignores case and breaks ties on first name, then id, in the
  chosen direction. The `lastName` search (here and in `GET /api/owners`) is a case-insensitive
  prefix match in which `%` and `_` are literal characters, not wildcards.
- **Bad input answers 400.** `ExceptionControllerAdvice` maps bean-validation failures (request
  parameters such as `size=0` or `page=-1`, and entity rules such as the telephone), parameter
  type mismatches (`page=abc`) and invalid sort values to a `400` ProblemDetail with the offending
  fields in `schemaValidationErrors`. Unexpected errors stay `500`, and data-integrity errors
  (a foreign key to a record that does not exist, a unique violation) answer `409` Conflict with
  a generic detail (PC012; they answered `404` before).
- **Root** (`RootRestControllerV1`): `GET /` redirects to
  `/petclinic/swagger-ui/index.html`.

Entities are converted to/from DTOs by MapStruct-generated mappers
(`OwnerMapper`, `PetMapper`, etc. in `mapper/`).

### Authorization

Method-level `@PreAuthorize` annotations are already present on the controller
methods of both API versions (36 across 9 controllers, e.g. `hasRole(@roles.OWNER_ADMIN)`; roles defined in
`security/Roles.java`: `ROLE_OWNER_ADMIN`, `ROLE_VET_ADMIN`, `ROLE_ADMIN`), but
enforcement is **on by default** (B-086): only the `local` profile, through
`application-local.properties`, activates `DisableSecurityConfig`, which permits all
requests unauthenticated. Every other profile set uses
`JwtAuthenticationConfig` (B-005): an OAuth 2 resource server that validates Amazon Cognito access tokens and maps their groups to roles
(there is no HTTP Basic and no password of our own). A denied check
answers 403 and a missing or invalid token answers 401, both as `application/problem+json` through one handler (`SecurityFailureHandler`, [ADR-0008](../adr/0008-security-failures-answer-401-or-403-as-problemdetail.md); see also [authorization-denied-status-code.md](authorization-denied-status-code.md)).
How the AI agent is authorized is decided in [ADR-0007](../adr/0007-ai-agent-acts-on-behalf-of-the-employee.md).
The API side of it is built (B-018): the agent's token alone has no authority, and with a grant handle (`X-Agent-Grant`) it may only do what both the server allowlist (empty in Release 1) and the grant permit. No grant can be created yet (B-085). `SecurityStartupGuard` refuses to start a secured-off or unconfigured application without `local`.

### Persistence

Spring Data JPA throughout. The active database is chosen by Spring profile
(`spring.profiles.active`, default `h2`); profile-specific config and
schema/seed SQL exist for `h2`, `hsqldb`, `mysql`, and `postgres`
(`src/main/resources/application-<profile>.properties`,
`src/main/resources/db/<profile>/`). In the default `h2` profile, schema and seed
data reload on every restart (`spring.sql.init.mode=always`) — convenient for
local dev, not representative of a persistent environment.

**Tests and the database.** Most tests run on HSQLDB, whose schema declares `last_name` as
`VARCHAR_IGNORECASE`, so text comparisons there are case-insensitive. H2 (the default) compares
text case-sensitively. Anything that depends on text comparison or sorting must therefore also be
tested on H2: `ClinicServiceH2Tests` runs the shared service tests on H2 and
`OwnerRestControllerV2IntegrationTests` runs the owner endpoints on H2, each with its own
in-memory database name (two test contexts sharing one name would run the schema twice).
PostgreSQL and MySQL are not exercised by the tests; the owner queries use portable JPQL
(`LOWER`, `LIKE ... ESCAPE '!'`, with `!` rather than a backslash because MySQL treats a backslash
specially in string literals).

### Cross-cutting concerns

- **Error handling**: `ExceptionControllerAdvice` is a global `@ControllerAdvice`
  that maps validation errors, data integrity violations, and uncaught exceptions
  to RFC 7807 `ProblemDetail` responses.
- **Validation**: bean validation annotations on entities/DTOs, plus a custom
  `@PetAgeValidation` constraint.
- **Observability**: Spring Boot Actuator is on the classpath; `CallMonitoringAspect`
  is a JMX-exposed AOP aspect that counts and times calls into `@Repository` beans
  (`petclinic:type=CallMonitor`).
- **API docs**: springdoc-openapi serves interactive Swagger UI from the running
  app (reachable via the root redirect above).

### Build & packaging

Standard Maven build (`./mvnw`). A `jib-maven-plugin` target
(`mvn compile jib:dockerBuild`) builds a container image locally
(`<docker.image.prefix>/spring-petclinic-rest`); no image is currently published to
a registry.

## PetClinic AI Agent (`petclinic-ai-agent`)

Spring Boot 4.1.1 skeleton with `spring-boot-starter-web` and
`spring-boot-starter-actuator` only — no AI/LLM SDK dependency, no REST client
for calling `spring-petclinic-rest`, no endpoints beyond the default Spring Boot
application class. Exists to establish the module and its place in the monorepo
ahead of implementation.

## PetClinic UI (`petclinic-ui`)

Vite + React 19 + TypeScript, with React Router and TanStack Query. It has an app
shell (header, navigation, an assistant-panel preview that is not connected to
anything), an Owners page (paged list from `GET /v2/owners`, searchable and sortable by last
name), Add and Edit owner pages (`POST` and `PUT /owners`) and an Owner details page with Delete.
It does not call
`petclinic-ai-agent` yet. Screens, navigation, endpoint mapping and visual conventions
are documented in [docs/ui](../ui/ui-overview.md).

## Infrastructure

`CLAUDE.md` names the target AWS stack (ECS/Fargate, RDS, CloudFront/S3, Secrets
Manager, Parameter Store, CloudWatch), but no infrastructure-as-code exists yet —
the `infrastructure/` directory at the repo root is a placeholder for this.
Today, the only way to run any of the three applications is locally
(`./mvnw spring-boot:run` for the two Spring Boot apps, `npm run dev` for the UI).

## Known coupling / design notes

A few things worth knowing before building on top of this:

- `Owner`/`Pet`/`Visit` are bidirectionally linked with `CascadeType.ALL` and
  eager fetching in both directions — loading an `Owner` always pulls its full
  pet/visit graph, and deleting one cascades through the others automatically
  (owner to pets to visits). `Pet.type` deliberately does not cascade, so deleting an
  owner never touches the pet types other pets share.
- `PetRepositoryImpl` hand-writes JPQL for cascading pet deletes, duplicating
  what the entity-level cascade is already supposed to do.
- `OwnerRestControllerV1`/`PetRestControllerV1` (v1) and `OwnerRestControllerV2`/
  `PetRestControllerV2` (v2) share the same `OwnerService`/`PetService`
  instances — there's no seam between API versions at the service layer.
