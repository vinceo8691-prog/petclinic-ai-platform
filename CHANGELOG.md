# Changelog

All notable changes to the PetClinic AI platform, one section per release. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versions follow the rules in
[docs/releasing.md](docs/releasing.md). One platform version covers the REST API, the UI and the agent.
Numbers like #19 are GitHub pull requests; the `PC` prefix is this project's own title convention.

There are five planned releases (`v0.1.0` to `v0.4.0`, then `v1.0.0`), described with their acceptance tests in
[docs/roadmap.md](docs/roadmap.md). No release has been tagged yet.

## [Unreleased]

### In progress

- Release 1, cloud foundation (`v0.1.0`): the pet screens (Add pet, Edit pet and Delete pet, PC015) are done; login and the
  agent-origin allowlist, Flyway, PostgreSQL, the first AWS deployment, restart and backup procedures and the demo
  are still to come.

### Baseline before Release 1

Everything below is already merged and will be part of the first tagged release. It is the foundation Release 1
builds on: a complete REST API, the owner screens, continuous integration, and the documentation and planning set.
Limitations today: security is off by default and the UI has no login; the UI has pet viewing but no pet
editing yet, and no visit or vet screens; the AI agent is an empty scaffold; nothing is deployed.

#### Added

- **REST API** (`spring-petclinic-rest`, derived from Spring's `spring-petclinic-rest` sample and modernized,
  see [docs/architecture/initial-petclinic-modernization.md](docs/architecture/initial-petclinic-modernization.md)):
  CRUD for owners, pets, pet types, specialties, vets and visits, user creation, contract-first OpenAPI.
- Paged owner listing with last-name search and sorting (`GET /api/v2/owners`), case-insensitive search that
  treats `%` and `_` literally (#13).
- Pet type counts (`petCount`, `visitCount`) on `GET /pettypes` and `GET /pettypes/{id}`, for delete
  confirmations (#23).
- **UI** (`petclinic-ui`, React, TypeScript, Vite): app shell, Owners list with search, sort, paging and page
  size, Add owner (#3), Owner details, Edit owner and Delete owner (#4).
- TypeScript API types generated from `openapi.yml`, with a CI freshness check (#19).
- Server field messages shown next to the owner form fields, and a permission message for refused writes
  (#22).
- **Continuous integration** on every pull request and on `main`: backend build and tests, UI lint, tests and
  build, Newman smoke tests; Dependabot for version and security updates; a protected `main` with
  squash-only merges (#5).
- Documentation: architecture decision records 0001 to 0009 (#14, #15, #17), architecture documents and five
  UML diagrams (#14), UI documents, the screens analysis (#20), project status, and the release roadmap,
  backlog, hosting ADR (0010, Proposed), release process, changelog and README added with the planning set.

#### Changed

- The owner telephone is validated as exactly 10 digits by the API and the UI (#13).
- Update and delete operations are documented in `openapi.yml` as `204 No Content` (#18); creates are
  documented as `201` (#19).
- An ADMIN role outranks the resource-scoped roles (ADR-0006).

#### Fixed

- Deleting an owner who has pets no longer fails: the pet type is a shared lookup row and is no longer
  deleted by cascade (#16).
- Bad input answers `400` instead of `500` (invalid telephone, invalid paging or sort values) (#13).
- A denied authorization check answers `403` instead of `500`.
- Data-constraint violations answer `409 Conflict` instead of `404` (#21).

#### Security

- Method-level authorization (`OWNER_ADMIN`, `VET_ADMIN`, `ADMIN`) is in place; enforcement is off by
  default and HTTP Basic is available when enabled. Login (Amazon Cognito), tokens and the delegation grant for the AI agent
  are designed (ADR-0007, ADR-0008, ADR-0009) but not built.
- Dependabot security updates are enabled.

[Unreleased]: https://github.com/vinceo8691-prog/petclinic-ai-platform/commits/main
