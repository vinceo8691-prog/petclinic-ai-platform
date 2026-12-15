# Security

Authentication, RBAC, IAM and trust boundaries. Dashed = target, not built yet.

## Trust boundaries and flows

The target for Releases 1 to 3 ([ADR-0010](../../adr/0010-aws-deployment-architecture.md), Proposed until its
spike): Amplify Hosting for the UI and ECS Express Mode for the API and, in Release 2, the agent.

```mermaid
flowchart TB
    subgraph zone0["Zone 0: untrusted, the internet"]
        browser["Staff browser"]
    end

    subgraph zone1["Zone 1: edge"]
        amp["Amplify Hosting<br/>static UI, HTTPS"]
        alb["Express Mode load balancer<br/>HTTPS, custom API domain"]
    end

    subgraph zone2["Zone 2: public subnets, tasks admit only the load balancer"]
        api["spring-petclinic-rest<br/>AuthN and RBAC enforced here"]
        agent["petclinic-ai-agent<br/>handles untrusted user text and model output"]
    end

    subgraph zone3["Zone 3: isolated subnets, data tier"]
        rds[("RDS<br/>only the API's security group")]
    end

    subgraph external["External AWS services"]
        cognito["Amazon Cognito<br/>employees, groups, hosted login"]
        bedrock["Amazon Bedrock<br/>models"]
    end

    sm["Secrets Manager<br/>DB credential, agent client secret"]
    ps["Parameter Store<br/>non-secret config"]

    browser -->|"1 HTTPS"| amp
    browser -->|"2 HTTPS, bearer token"| alb
    browser -.->|"hosted login, PKCE"| cognito
    alb --> api
    alb -.-> agent
    api -.->|"validates tokens, public keys"| cognito
    agent -.->|"3 REST reads, machine token and grant handle"| api
    agent -.->|"4 HTTPS, task role"| bedrock
    agent -.->|"client credentials"| cognito
    api -->|"5 JDBC, TLS"| rds
    api -.->|"IAM task role"| sm
    api -.->|"IAM task role"| ps
    agent -.->|"IAM task role"| sm
    agent -.->|"IAM task role"| ps

    classDef target stroke-dasharray: 5 5
    class agent,bedrock,sm,ps,amp,alb,rds,cognito target
```

Boundary crossings that need a control:

| # | Crossing | Control |
|---|---|---|
| 1 | Internet to the UI host | TLS; Amplify serves static files only and holds no secret |
| 2 | Internet to the API | Only the load balancer is public; task security groups admit only the load balancer; the API authenticates every request itself; CORS allows only the UI origin |
| 3 | Agent to API | The request carries the agent's own machine token (no authorities) and a delegation grant handle (read-only, minutes of lifetime, created by the UI with the employee's token); the API resolves the grant, authorizes the employee's roles, and caps the agent to a default-deny allowlist; no network-level trust |
| 4 | Agent to the model | Over the public Bedrock endpoint with the task's IAM role (no stored model key); prompts must not contain more data than the task needs. A VPC interface endpoint is the costed alternative (ADR-0010) |
| 5 | API to database | Security group allows only the API tasks; database credentials from Secrets Manager |

## Authentication (built, off by default)

- `petclinic.security.enable=false` (the default) activates `DisableSecurityConfig`, which permits
  every request unauthenticated. **Anything deployed must not run this way:** the target inverts the
  default (security is on unless the explicit `local` profile turns it off), and a deployed profile refuses
  to start without valid authentication settings ([ADR-0009](../../adr/0009-login-and-authentication-mechanism.md)).
- `true` activates `JwtAuthenticationConfig` (B-005, built): an OAuth 2 resource server. The `Authorization: Bearer` access token is checked (signature against the pool keys, issuer, expiry with 30 s of skew, `token_use=access`, `client_id` equal to the SPA client) and Cognito groups map to the three roles. Failures answer 401 or 403 as `ProblemDetail` through `SecurityFailureHandler` (ADR-0008). There is no HTTP Basic and no password of our own. CSRF is disabled; with Cognito tokens sent only in the
  `Authorization` header and never in a cookie, CSRF is not a risk, and the risk moves to XSS (ADR-0009).
- **Also decided (ADR-0009, accepted), not yet built:** the employee token lasts
  15 minutes, is held in memory only, and no refresh token is kept (B-006). TLS terminates at the load balancer and Amplify.

## RBAC (built)

```mermaid
flowchart TB
    admin["ROLE_ADMIN<br/>create users, plus everything below"]
    owner["ROLE_OWNER_ADMIN<br/>owners, pets, visits, read pet types"]
    vet["ROLE_VET_ADMIN<br/>vets, specialties, pet types"]
    admin -->|"implies"| owner
    admin -->|"implies"| vet
```

- Enforced per controller method with `@PreAuthorize("hasRole(@roles.X)")`.
- `ROLE_ADMIN > ROLE_OWNER_ADMIN` and `ROLE_ADMIN > ROLE_VET_ADMIN` come from a `RoleHierarchy`
  bean ([ADR-0006](../../adr/0006-admin-role-hierarchy.md)); `OWNER_ADMIN` and `VET_ADMIN` do not
  imply each other.
- A denied check answers 403, not 500
  ([note](../authorization-denied-status-code.md)).
- **Roles are not split into read and write** (`OWNER_ADMIN` gates owner reads and writes).
  That is why the agent acts as the employee instead of holding a role of its own: a global
  read role would let a `VET_ADMIN` read owner data through the assistant (confused deputy).
- **The hierarchy is unchanged** by the agent work
  ([ADR-0007](../../adr/0007-ai-agent-acts-on-behalf-of-the-employee.md)). An agent-origin
  ceiling (a default-deny allowlist, today the owner lookup only) is a separate restrictive check,
  because a role hierarchy can only add authority.

## IAM (target)

| Principal | Allowed | Not allowed |
|---|---|---|
| API task role | Read its DB secret and its Parameter Store path; write its own CloudWatch log group | Read the agent's secrets |
| Agent task role | Read its own secret (the Cognito client secret) and Parameter Store path; invoke the chosen Bedrock models; write its own log group | Read the DB secret; any RDS access |
| ECS task execution role | Pull images from ECR, write logs, inject secrets at startup | Anything at runtime inside the app |
| CI deploy role | Push images, update ECS services (assumed through GitHub OIDC, no long-lived keys) | Read secret values |

Each service gets its own task role and its own secrets so that compromising the agent does not
yield database access, which backs the architecture rule structurally.

## AI-specific risks

- **Prompt injection.** The agent reads user-typed text (owner names, visit descriptions), so
  data can carry instructions. Treat model output as untrusted input: tools are a fixed
  allowlist, and the backend validates every call as it would any client's.
- **Confirmation is consent, not authorization.** The UI dialog proves a human agreed; the
  backend still enforces what is permitted. The agent has no write tool; the UI executes the
  confirmed write with the employee's own token and the exact payload shown.
- **Confused deputy.** The agent's reach equals the requesting employee's, never more.
- **Data to the LLM and cross-user state.** Only data the employee may see goes into a prompt;
  agent memory and caches are per user.
- **No raw credentials through the agent.** The employee's password goes only to Cognito's hosted
  login; the UI asks the API for a short-lived, read-only delegation grant and gives the agent only
  its opaque handle, which the agent never logs or prompts. It never receives the employee's own token
  (ADR-0007 decision 1). Basic forwarding is not an accepted interim.
- **Audit.** The backend logs a structured event per owner write, marking whether it carries an
  AI-assisted claim (employee, target,
  outcome, time and grant id are server-derived; no record contents). The "AI-assisted" mark, operation and
  proposal id come from the browser, so they are claims, not proof; the agent logs its proposals
  so they can be matched. It is an audit record, not independently verified evidence, and it is
  not tamper-resistant; that would need server-side confirmation records with integrity
  protection (ADR-0007 decision 9).
- **Secrets.** Model access uses the agent's IAM role, so no model key exists to leak; the agent's
  Cognito client secret never goes to the browser; tokens, grant handles and passwords never go to logs,
  prompts, images or repository config.
- **Security failures.** 401 for not authenticated, 403 for not permitted (including the agent
  cap), as one `ProblemDetail` through one path; no 500, no role names in bodies
  ([ADR-0008](../../adr/0008-security-failures-answer-401-or-403-as-problemdetail.md)).
