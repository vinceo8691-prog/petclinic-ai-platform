# PetClinic AI Platform

A veterinary clinic system with an AI assistant that is safe by construction, built in the open as a
series of tagged releases. Clinic staff manage owners, pets and visits in a React application; a
separate AI agent will answer questions from live clinic data and propose changes, but it **can never
write**: a person reviews and applies every change.

[![Backend CI](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/backend-ci.yml/badge.svg?branch=main)](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/backend-ci.yml)
[![UI CI](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/ui-ci.yml/badge.svg?branch=main)](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/ui-ci.yml)
[![API smoke tests](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/newman-smoke-tests.yml/badge.svg?branch=main)](https://github.com/vinceo8691-prog/petclinic-ai-platform/actions/workflows/newman-smoke-tests.yml)
[![Latest release](https://img.shields.io/github/v/release/vinceo8691-prog/petclinic-ai-platform?sort=semver)](https://github.com/vinceo8691-prog/petclinic-ai-platform/releases)

**Status:** the foundation is built (REST API, owner screens, CI, documentation) and **Release 1, the cloud
foundation (`v0.1.0`), is in progress**: pets, login, PostgreSQL with Flyway, and the first AWS deployment. Five
releases are planned, and Release 1 has no target date; see [What is built](#what-is-built) and the
[roadmap](docs/roadmap.md). This is a personal portfolio project.

## Why this project

Most "AI assistant" demos let the model call whatever it wants. This project is about the harder, more
realistic problem: an assistant inside a system that holds personal data, where **the assistant must
never see or change more than the employee asking is allowed to**, whatever the model is tricked into
attempting. The business API stays the single authority; the assistant is a read-only, short-lived,
per-employee guest, and every change goes through a human.

## Screenshots

| Owners: search, sort, paging | Owner details with pets and visits |
|---|---|
| ![Owners list](docs/images/owners-list.png) | ![Owner details](docs/images/owner-details.png) |

| Delete confirmation states the consequence | Validation next to the fields |
|---|---|
| ![Delete owner dialog](docs/images/delete-owner-dialog.png) | ![Add owner validation](docs/images/add-owner-validation.png) |

<sub>Captured from the current baseline against the seed data. Screenshots are refreshed with each release.</sub>

## What is built

| Release | Weeks | Theme | State |
|---|---|---|---|
| Baseline | done | REST API, owner screens, CI, ADRs and documentation | ✅ merged, untagged |
| 1 (`v0.1.0`) | 1 to 7 | **Cloud foundation**: pets, employee login and the agent-origin allowlist, PostgreSQL and Flyway, AWS hosting, restart and backup tests, demo | 🚧 in progress (pet screens done) |
| 2 (`v0.2.0`) | 8 to 10 | **First AI capability**: the delegation grant, one read-only tool and one human-approved proposal | planned |
| 3 (`v0.3.0`) | 11 to 13 | **Complete PetClinic workflows**: visits, vets, reference data, end-to-end tests, monitoring | planned |
| 4 (`v0.4.0`) | 14 to 16 | **AI follow-up plans**: a clinician-reviewed, AI-drafted plan from pet history | planned |
| 5 (`v1.0.0`) | 17 to 19 | **RAG and production engineering**: cited answers, evaluation, load tests, final review | planned |

Acceptance criteria for every release are in the [roadmap](docs/roadmap.md); what shipped is in the
[changelog](CHANGELOG.md) and the [GitHub releases](https://github.com/vinceo8691-prog/petclinic-ai-platform/releases).

**Today you can:**
- Use a complete REST API for owners, pets, pet types, specialties, vets and visits, defined contract-first
  in OpenAPI, with RFC 7807 `ProblemDetail` errors (400, 403, 404 and 409 mapped on purpose).
- Search owners by last name (case-insensitive prefix), sort and page them, and add, edit and delete an
  owner in the UI, and add, edit and delete a pet from the owner details page, with validation that mirrors the
  server and messages shown next to the right field.
- Rely on CI for every change: backend build and tests, UI lint, tests and build, and API smoke tests.

**Not yet:** visit and vet screens; login screens (the API needs a Cognito token unless it runs with the `local` profile); the AI agent (an empty
scaffold); any AWS deployment.

## Architecture

```mermaid
flowchart LR
    user["Clinic staff"]

    subgraph ui["petclinic-ui (React, TypeScript)"]
        pages["Screens"]
        panel["Assistant panel<br/>proposal review and confirm"]
    end

    subgraph api["spring-petclinic-rest (Spring Boot)"]
        rest["REST API, OpenAPI contract<br/>method security"]
        issuer["Token issuer and delegation"]
    end

    subgraph agent["petclinic-ai-agent (Spring AI)"]
        loop["One bounded agent<br/>read-only tools"]
    end

    db[("PostgreSQL / H2")]
    bedrock["Amazon Bedrock"]

    user --> pages
    pages --> rest
    rest --> db
    panel -.->|"short-lived delegation grant"| loop
    loop -.->|"REST reads, as the employee"| rest
    loop -.-> bedrock
    panel -.->|"confirmed write, employee token"| rest
    pages -.->|"login"| issuer

    classDef planned stroke-dasharray: 5 5
    class panel,issuer,agent,loop,bedrock planned
```

<sub>Solid lines are built; dashed lines are planned (see the roadmap). Hosting target for Release 1: AWS
(Amplify Hosting and ECS Express Mode with RDS PostgreSQL, proposed in
[ADR-0010](docs/adr/0010-aws-deployment-architecture.md)).</sub>

Three rules shape everything:

1. **The REST API owns the business data and enforces authorization.** The agent never touches the database.
2. **The agent acts as the employee who asked, under a short-lived, revocable, read-only delegation grant**, never a
   password, never the employee's token, and with a machine credential that carries no authority on its own.
3. **The agent never writes.** It returns a structured proposal from a closed contract; the UI shows the
   exact before and after and sends the change itself, with the employee's own token, after a human confirms.

## Security by design

The AI design is written down before it is built, so each guarantee can be tested when it is:

- A confirmation dialog is consent, not authorization: permission is enforced by the backend, not by the
  agent or the UI.
- Prompt injection is assumed. Names and notes typed into records are untrusted text, so the controls that
  matter are the deterministic ones outside the model: a fixed read-only tool list, a backend allowlist for
  agent-origin requests, a closed proposal schema, bounded steps and budgets, and human approval.
- Concurrent edits, audit records, token lifetimes and the gaps that remain are stated openly as
  production-readiness gates ([ADR-0007](docs/adr/0007-ai-agent-acts-on-behalf-of-the-employee.md)).

The API is **secured by default**: it validates Cognito tokens, and only the `local` profile turns security off. No login screen exists yet; the design is in the ADRs.
Employee login (Amazon Cognito) and the backend rule that confines agent requests to a default-deny allowlist arrive in Release 1 (`v0.1.0`);
the delegation grant API and the agent itself follow in Release 2 (`v0.2.0`). Release 1 has no target date, and dates are set again after it ships; see the
[roadmap](docs/roadmap.md).

## Decisions

Significant decisions are recorded as architecture decision records:

| ADR | Decision | Status |
|---|---|---|
| [0001](docs/adr/0001-use-a-monorepo.md) | One monorepo for the three applications | Accepted |
| [0002](docs/adr/0002-separate-ai-agent-from-ui-and-rest-api.md) | The AI agent is its own deployable | Accepted |
| [0003](docs/adr/0003-use-react-and-typescript-for-the-frontend.md) | React and TypeScript for the UI | Accepted |
| [0004](docs/adr/0004-standardize-on-spring-data-jpa.md) | Spring Data JPA everywhere | Accepted |
| [0005](docs/adr/0005-split-clinicservice-into-per-aggregate-services.md) | Per-aggregate services | Accepted |
| [0006](docs/adr/0006-admin-role-hierarchy.md) | An ADMIN role outranks the resource roles | Accepted |
| [0007](docs/adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) | The agent acts on behalf of the employee and never writes | Accepted (amendment 9 accepted 2026-10-29) |
| [0008](docs/adr/0008-security-failures-answer-401-or-403-as-problemdetail.md) | Security failures answer 401 or 403 as ProblemDetail | Accepted 2026-12-15 (amended) |
| [0009](docs/adr/0009-login-and-authentication-mechanism.md) | Employee login with Amazon Cognito; fail closed | Accepted |
| [0010](docs/adr/0010-aws-deployment-architecture.md) | AWS hosting for Release 1 (Amplify Hosting, ECS Express Mode, RDS) | Proposed |
| [0013](docs/adr/0013-provision-aws-with-cdk-typescript.md) | Provision AWS with AWS CDK in TypeScript | Superseded by 0016 |
| [0015](docs/adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md) | The UI on Amplify first, then CloudFront and S3 | Proposed |
| [0016](docs/adr/0016-provision-aws-with-terraform.md) | Provision AWS with Terraform | Accepted |

## Tech stack

| Area | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring MVC, Spring Data JPA, Spring Security, MapStruct, OpenAPI Generator, springdoc |
| Frontend | React 19, TypeScript, Vite, TanStack Query, React Router, Vitest and Testing Library |
| Data | H2 by default; HSQLDB, MySQL and PostgreSQL profiles (PostgreSQL is the deployment target) |
| AI (planned) | Spring AI, Amazon Bedrock, Bedrock Guardrails (evaluated) |
| Delivery | GitHub Actions, Dependabot, Jib container images |
| Cloud (planned) | AWS (us-east-1): Amplify Hosting for the UI at first, then CloudFront and S3; ECS Fargate (Express Mode); RDS PostgreSQL; Secrets Manager; Parameter Store; CloudWatch |

## Run it locally

Prerequisites: Java 25 and Node 24 (the versions CI uses).

```sh
# Terminal 1: the REST API (http://localhost:9966/petclinic/)
cd spring-petclinic-rest
./mvnw spring-boot:run "-Dspring-boot.run.profiles=h2,local"   # local: security off

# Terminal 2: the UI (http://localhost:5173, proxies /petclinic to the API)
cd petclinic-ui
npm ci
npm run dev
```

- Interactive API documentation: <http://localhost:9966/petclinic/swagger-ui.html>
- Health check: <http://localhost:9966/petclinic/actuator/health>
- The default profile is an in-memory H2 database that is reseeded on every start. Other databases and
  security settings are described in the [backend readme](spring-petclinic-rest/readme.md).

Tests and checks:

```sh
cd spring-petclinic-rest && ./mvnw test
cd petclinic-ui && npm test && npm run lint && npm run build
```

## Repository layout

| Path | What it is |
|---|---|
| `spring-petclinic-rest/` | The REST API, the system of record |
| `petclinic-ui/` | The React application |
| `petclinic-ai-agent/` | The AI agent (an empty Spring Boot scaffold today) |
| `docs/` | Roadmap, backlog, ADRs, architecture and UI documents, project status |
| `.github/` | CI workflows, Dependabot, the pull request template |
| `infrastructure/` | Infrastructure as code (not started; planned for Release 1) |

## Documentation

| Read this | To learn |
|---|---|
| [docs/roadmap.md](docs/roadmap.md) | What each release contains and how it is accepted |
| [docs/backlog.md](docs/backlog.md) | The prioritized list of everything planned |
| [docs/project-status.md](docs/project-status.md) | What is happening this week |
| [docs/architecture/system-overview.md](docs/architecture/system-overview.md) | How the system works today |
| [docs/architecture/uml/](docs/architecture/uml/README.md) | Context, component, sequence, security and deployment diagrams |
| [docs/ui/ui-overview.md](docs/ui/ui-overview.md) | The UI's conventions, screens and navigation |
| [docs/releasing.md](docs/releasing.md) | How versions are tagged and published |
| [CHANGELOG.md](CHANGELOG.md) | What shipped in each release |

## How the project is run

- Small branches, one pull request at a time, titled `PCnnn_Short_Name` and numbered in order.
- CI on every pull request and again on `main`; squash merges only; `main` is protected.
- Every pull request gets a written review comment before it is merged.
- Tests accompany new behaviour; new dependencies are explained; security implications are written down.
- Parts of the code and documentation are written with an AI coding assistant under the rules in
  [CLAUDE.md](CLAUDE.md); the same checks and review apply to them.

## License and credits

The repository is licensed under the [Apache License 2.0](LICENSE); see [NOTICE](NOTICE). The REST API began as a
fork of Spring's [`spring-petclinic-rest`](https://github.com/spring-petclinic/spring-petclinic-rest) sample,
which carries the same license ([spring-petclinic-rest/LICENSE.txt](spring-petclinic-rest/LICENSE.txt)) and
whose copyright notices stay in the source files.

<sub>This README is updated in every release: the status table, "What is built", the screenshots and the
quick start are part of the [release checklist](docs/releasing.md).</sub>
