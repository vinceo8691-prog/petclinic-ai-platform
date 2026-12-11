# 10. Host Release 1 on AWS with Amplify Hosting, ECS Express Mode and RDS PostgreSQL

Date: 2026-10-24, revised 2026-10-25

## Status

Proposed. Nothing here is built. The first draft (2026-10-24) recommended a hand-built stack; the owner's
release plan then named Amplify Hosting and App Runner as the hosting candidates for Release 1. App Runner turned
out to be closed to new customers, so this revision compares the real options and recommends one. It remains a
proposal until the time-boxed spike described below has answered its open questions and the owner has confirmed
the choices marked ⚠️.

**Decided by the owner on 2026-10-25:** the first release uses Amplify Hosting for the UI; the UI moves to
CloudFront and S3 when Releases 4 and 5 are deployed ([B-080](../backlog.md)); every AWS deployment is in
**us-east-1**.

Facts marked **[V]** were checked against AWS's own documentation on 2026-10-25 (sources at the end). Prices are
rounded on-demand figures marked "(approx.)" and must be re-checked with the AWS Pricing Calculator before they
are relied on.

## Context

`CLAUDE.md` names the AWS technology: ECS/Fargate, RDS, CloudFront/S3, Secrets Manager, Parameter Store and
CloudWatch. [ADR-0002](0002-separate-ai-agent-from-ui-and-rest-api.md) fixes three deployables that scale
independently, and [ADR-0007](0007-ai-agent-acts-on-behalf-of-the-employee.md) fixes how the agent is authorized.
[The release plan](../roadmap.md) makes **AWS hosting selection, database lifecycle, employee authentication and
session strategy, and deployment security** the architectural decisions of Release 1, and asks for HTTPS, secure
credentials, a reproducible deployment, persistent data across restarts and a documented backup and restore.

This is a **portfolio project** paid for by one person, so three forces pull against each other:

- It should look and behave like a real, secured system (HTTPS, least privilege, no public database, deployments
  from CI, no long-lived credentials).
- It must be affordable and quick to build: Release 1 also contains login, pets, Flyway and the tests.
- It must be destroyable and recreatable from code, so a demonstration never depends on console-only state.

Facts about the code that shape the choices:

| Fact | Consequence |
|---|---|
| The API runs under the context path `/petclinic` on port 9966; the UI calls `/petclinic/api` by default | A same-origin proxy is possible, but not required if CORS is configured |
| The controllers carry a bare `@CrossOrigin`, which allows every origin | Production needs an explicit allowlist of the UI's origin (a security task, B-012) |
| The default profile is in-memory H2 and seed SQL runs on every start; a `postgres` profile exists | Flyway and PostgreSQL tests are prerequisites (B-007, B-008); demonstration data loads once |
| `jib-maven-plugin` is configured for the API | Images are built in CI without a Docker daemon |
| Security is off by default; login does not exist yet | Nothing is deployed publicly before login (it is part of Release 1) |
| The agent (Release 2) calls the API and Amazon Bedrock | A second service and an IAM role for the model will be added to whatever is chosen |

## The candidate stacks

| | UI | API | Status |
|---|---|---|---|
| **A** | AWS Amplify Hosting | ECS Express Mode (Fargate) | **Recommended for Release 1** |
| **B** | CloudFront and S3 | Hand-built ECS Fargate, ALB, NAT or endpoints | The first draft of this ADR; the fallback and the long-term target |
| **C** | Amplify Hosting | AWS App Runner | **Not available**: [V] App Runner "is no longer open to new customers" (from 2026-04-30). Existing customers can keep using it, but AWS does "not plan to introduce new features" and recommends ECS Express Mode. Usable only if the AWS account already used App Runner before the cutoff, and a dead end for a portfolio even then |

What **ECS Express Mode** is [V]: from a container image and two IAM roles, one API call provisions "a
Fargate-based ECS service with a unique accessible URL, load balancer with SSL/TLS, auto scaling policies,
monitoring, and networking components". It is ordinary ECS on Fargate (so it matches `CLAUDE.md`), has no extra
charge beyond the underlying resources (Fargate, ALB, logs, data transfer), shares an Application Load Balancer
across services with the same networking to save cost, keeps every resource visible and manageable in your account,
supports public or private HTTPS applications, and can be created through the console, CLI, SDKs, CloudFormation
and Terraform. AWS publishes a GitHub Action for deploying to it. It was designed as App Runner's successor.

## Decision

### 1. Stack A for Release 1; keep B as the way out

Use **Amplify Hosting** for the React build and **ECS Express Mode** for the API (and, in Release 2, the agent as a
second Express service sharing the load balancer), with **RDS PostgreSQL**. Express Mode resources are normal ECS
resources, so growing into stack B later (a custom load balancer, CloudFront, private subnets) is an evolution, not
a rewrite ([B-071](../backlog.md)). Choose B immediately if the spike shows a blocker in section 12.

**Amplify is the interim UI host.** The staged move and its consequences are recorded in
[ADR-0015](0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md). Per the owner's decision, the UI moves to CloudFront and S3 when Releases 4
and 5 are deployed. That move changes only how the UI is served and deployed (**UI only**, owner decision 2026-10-25). The Spring Boot
API keeps its own Express endpoint, and routing it through CloudFront is a **separate decision**, taken after
Releases 1 to 3 (section 13). The scope of Release 1 is not widened to remove CORS. `CLAUDE.md` lists CloudFront
and S3 as the end state and notes Amplify as the interim host.

### 2. Frontend: Amplify Hosting

- Serves the Vite build over HTTPS on an Amplify domain, with a rule that returns `index.html` for UI routes so
  React Router deep links work.
- The API address is baked in at build time (`VITE_PETCLINIC_API_URL`); it is public configuration, never a
  secret ([ui-overview](../ui/ui-overview.md)).
- ⚠️ **How it is deployed.** Amplify can build from the GitHub repository on each push, which would deploy `main`
  without the tag and approval gate chosen below. The proposal is to build in GitHub Actions and push the finished
  files to Amplify as a manual deployment (!) so the same tag-triggered, approved workflow deploys UI and API. To
  verify in the spike, including how a monorepo build is configured.
- Pricing is per build minute, stored gigabyte and gigabyte served, a few dollars at demonstration traffic (approx.).

### 3. Backend: ECS Express Mode

- One service for `spring-petclinic-rest`: health check on Actuator under the context path
  (`/petclinic/actuator/health`, readiness group); minimum 1 and maximum 2 tasks; starting size ⚠️ 0.5 vCPU and
  1 GB, measured and adjusted after the first deployment.
- **The API is served at a custom domain** (decided 2026-10-26, [B-087](../backlog.md), which replaces the optional
  B-065 for the API). The environment runs on demand (section 11), so the service is destroyed and recreated, and
  (!) its default Express endpoint most likely changes each time (confirm in the spike). A UI that has the API
  address built in would break. A domain the owner holds, pointed at the new endpoint on every create, keeps the
  address, the CORS allowlist and the Cognito settings stable. About 12 USD a year for the name plus about
  0.50 USD a month for a Route 53 hosted zone (approx.); the certificate is free (ACM). (!) Confirm that Express Mode
  accepts a custom domain and certificate, and how the DNS record is updated on create (done by the `compute/`
  Terraform root, ADR-0016). The UI keeps its Amplify domain, which is stable because the Amplify app is not destroyed.
  ⚠️ Domain name and registrar are the owner's to choose and must not be a name that implies a real clinic.
- Images from ECR, tagged with the release and the commit; deployments always name an explicit version.
- Rolling deployment with automatic rollback if new tasks are unhealthy (!) to confirm how Express Mode exposes
  the ECS deployment circuit breaker.
- The agent (Release 2) is a second Express service on the same load balancer; the agent reaches the API through
  the load balancer's private address or ECS Service Connect (decided then).
- **Path from the agent to Amazon Bedrock (note for Release 2, decided in the model provider ADR, 0012).** Stack A has no
  NAT gateway and its tasks run in public subnets, so the agent can reach Bedrock's public endpoint over the internet
  with its task role, at no extra cost, and the task's security group still admits no inbound traffic except from the
  load balancer. A **VPC interface endpoint** for Bedrock would keep that traffic on the AWS network, but it is billed
  per hour per availability zone plus data (approx., (!) check the price) and the endpoint's security group becomes one
  more resource to manage; it is the choice if the security review (Release 5) requires private egress or if stack B's
  NAT is adopted. ⚠️ The earlier architecture review assumed an interface endpoint to avoid NAT; with stack A there is
  no NAT to avoid. [05-deployment.md](../architecture/uml/05-deployment.md) was redrawn for stack A on 2026-10-29.

### 4. Browser to API: direct, cross-origin, with a strict allowlist

The UI (Amplify domain) calls the API (Express endpoint) directly over HTTPS. The API's CORS configuration
replaces the open `@CrossOrigin` with an explicit allowlist taken from configuration (the UI origin), allows the
`Authorization` header and answers preflight requests without authentication. A same-origin proxy through Amplify's
rewrite rules is possible but is not assumed: how it treats the `Authorization` header and long requests is not
established (!), and CORS keeps the browser path simple and explicit. Bearer tokens are sent only over HTTPS.
This direct arrangement holds through Release 3 and, unless section 13 decides otherwise, after the UI moves to
CloudFront too; at that move the allowlisted origin changes to the new UI origin and the old one is refused.

### 5. Network and exposure

- A dedicated VPC (not the default one), two availability zones. AWS's resource documentation says Express Mode builds an
  internet-facing load balancer from public subnets and an internal one from private subnets (read from a
  search summary of that page; confirm in the spike), so the public API is assumed to run in public subnets.
- ⚠️ **Trade-off, stated plainly:** with stack A the API tasks sit in public subnets and receive public IP addresses.
  Their security group accepts traffic **only from the load balancer's security group**, and they need no NAT
  gateway (a saving of about 33 USD a month, approx.). Stack B can put tasks in private subnets, which is the
  stronger posture, at the price of a NAT gateway or endpoints. Release 5's security review decides whether to
  move (!) after confirming in the spike whether Express Mode can place tasks in private subnets behind a
  public load balancer.
- **The database has no route to the internet** (isolated subnets) and accepts connections only from the API's
  security group. **Nothing else reaches it, including the agent** (ADR-0002).
- No SSH, ECS Exec disabled, no wide-open security group rules.

### 6. Database lifecycle: RDS for PostgreSQL

- Single-AZ `db.t4g.micro` (or `small`), gp3 storage with autoscaling, encryption at rest, automated backups for
  7 days, deletion protection on while the environment holds data worth keeping.
- **Schema by Flyway** ([B-007](../backlog.md), the release plan's choice): versioned migrations create the same
  schema locally and on AWS; the API applies them at startup. A rollback of the application does not roll back the
  schema, so every migration must work with the previous release (add first, remove later).
- **Demonstration data** is loaded once, by a versioned migration kept apart from the schema migrations and enabled
  only where wanted (⚠️ a separate Flyway location per environment), never by re-running seed SQL on startup.
  Restarting or redeploying the API therefore keeps the data, which is the Release 1 acceptance test.
- **Backup and restore** is documented and rehearsed once in Release 1 (a snapshot restored to a new instance, the
  API pointed at it, the records checked) and again in Release 5.
- **Teardown** takes a final snapshot unless the owner chooses otherwise; the snapshot is how data survives a
  recreated environment. ⚠️ Backups contain personal data, so retention stays short and the demonstration uses
  synthetic records.
- Multi-AZ, a read replica or RDS Proxy are decided later with measurements ([B-067](../backlog.md)).

### 7. Secrets and configuration

- **Secrets Manager:** the database credential (managed by RDS, rotation available) and, from Release 2, the **agent's
  Cognito client secret** ([ADR-0009](0009-login-and-authentication-mechanism.md), [ADR-0007](0007-ai-agent-acts-on-behalf-of-the-employee.md)
  amendment 9; on its own it carries no authority, with a rotation runbook). **There is no signing key of ours and no KMS
  key**: employee tokens are signed by Cognito and delegation uses database grants. Injected into the service as secrets, never baked into
  images, committed or logged. (!) Confirm in the spike that Express Mode services can take container secrets from
  Secrets Manager; if not, stack B is chosen or the service is adjusted through ECS directly.
- **Parameter Store:** non-secret settings (active profile `postgres`, `petclinic.security.enable=true`, the UI
  origin for CORS, log levels, model identifiers).
- The agent has no stored model credential: Bedrock is called with the task's IAM role (Release 2).
- **Identity configuration:** Amazon Cognito is the identity provider ([ADR-0009](0009-login-and-authentication-mechanism.md),
  accepted 2026-10-29). The user pool (Essentials tier), the groups `ADMIN`, `OWNER_ADMIN` and `VET_ADMIN`, the public SPA
  client, the agent's confidential machine client, its resource server and scope, and the hosted login domain are created by the
  `persistent/` Terraform root ([ADR-0016](0016-provision-aws-with-terraform.md)), one pool per environment, kept when the
  compute is destroyed. The issuer and client ids are configuration, not secrets, but they are required: a deployed service with missing or
  invalid authentication settings **fails to start** rather than running open (see Security implications). The exact redirect
  and logout URLs are the Amplify origin (and `localhost` only in the development pool).
- **Delegation grants:** a table created by a Flyway migration in the same database (hashed handles, expiry, revocation), with a
  scheduled cleanup of expired rows. The API reads it from the primary instance. The agent never reaches the database; it
  presents a handle to the API (ADR-0002, ADR-0007).

### 8. Infrastructure as code

**Terraform**, in `infrastructure/`, in three roots by lifecycle (`bootstrap/`, `persistent/`, `compute/`) with remote
state in S3. **Decided 2026-10-31 and accepted 2026-11-02 in [ADR-0016](0016-provision-aws-with-terraform.md)**, which
supersedes the CDK choice of [ADR-0013](0013-provision-aws-with-cdk-typescript.md) (2026-10-26). (!) Confirm in the spike
that the AWS provider can create an ECS Express Mode service and that it accepts container secrets.

### 9. CI/CD

- GitHub Actions deploys; the existing CI stays the gate on every pull request and on `main`.
- **No long-lived AWS keys.** GitHub authenticates to AWS with OIDC: a role whose trust policy names this repository
  and the deployment environment, limited to what deploying needs. A separate, manually used bootstrap role creates
  it.
- A release tag starts the workflow: build and push images, deploy the API (the AWS action for Express Mode, (!)
  version to pin), deploy the UI, run the smoke tests against the live URL. The job runs in a GitHub environment
  with a required reviewer, so a human approves each deployment.
- Order: API first (backward compatible), then UI. Previous UI builds are kept for a fast restore.

### 10. Observability

Structured logs to CloudWatch (30 days), with no personal data: the API's DEBUG logging of rejected values stays off
in the deployed profile, as is debug logging of `org.springframework.web` (it logs response bodies, which include a delegation
handle). The `X-Agent-Grant` header and `Authorization` are redacted in every application, load balancer and access log.
Alarms to an email topic for API 5xx rate and latency, no running tasks, database CPU,
connections and storage, and the budget. Health-check detail and tracing arrive in Release 3.

**Scope by release (owner decision 2026-11-13).** Release 1 builds only what needs no guessing: log hygiene (above), one
exception handler that gives every error the same `ProblemDetail` shape with no stack trace and no personal data
(it is also what the 401 and 403 handlers of ADR-0008 sit behind), and alarms on the metrics AWS already publishes
(load balancer 5xx and latency, running task count, database CPU, connections and storage). **Custom application
metrics are deferred to Release 2**, when the agent exists and there is something worth measuring (tool calls and
their latency, proposals approved or rejected, Bedrock token usage, grant refusals); the list is decided then and
recorded, starting from the per-turn telemetry of roadmap Release 2, criterion 16 (B-083). **The request correlation id
moves from Release 3 to Release 2**, because that is the first release in which one user action crosses the UI, the
agent and the API: one filter sets the id, puts it in the log context and returns it in the error body.
Release 3 extends it to every endpoint family. This refines this section; it is not a new decision.

### 11. Cost control

Resources are tagged `project=petclinic` and `release=vX.Y.Z`; AWS Budgets alert at 50, 80 and 100 percent of a
ceiling of **50 USD a month** (decided by the owner 2026-10-26, so alerts at 25, 40 and 50 USD); one command removes the whole environment and is run once before Release 1 is
tagged. Rough idle cost of stack A (approx., on-demand, one API task, no agent, low traffic): one 0.5 vCPU / 1 GB
Fargate task about 15 USD, the load balancer about 16 to 22 USD, `db.t4g.micro` single-AZ about 12 to 15 USD plus
storage, Amplify, secrets and logs a few dollars, so **roughly 50 to 60 USD a month while running**, close to
nothing when destroyed. Stack B costs about 85 to 100 USD (it adds the NAT gateway). The agent adds a task's cost
and Bedrock usage per token. ⚠️ Replace these with the Pricing Calculator and the first month's bill.

**The UI's later move to CloudFront and S3 (owner decision 2026-10-25, backlog B-080) and the stack choice (2026-10-26).**
Moving the UI only is about cost-neutral (approx., (!) verify): S3 storage for one build is pennies, CloudFront's
always-free tier (about 1 TB out and 10 million requests a month) covers demonstration traffic, the certificate is free
(ACM), and idle cost is near zero, against a few dollars a month for Amplify. The 50 USD ceiling is unaffected. The API
stays on ECS Express Mode (stack A) for all planned releases; stack B is **not planned** (portfolio focus on AI solutions
architecture, backlog B-071). Because the environment runs on demand, stack B's extra cost (the NAT gateway and so on)
would be hourly and small; what stops it is build effort in a release that already runs over. Reconsider if the Release 5
security review requires private-subnet tasks.

**On demand (decided 2026-10-26).** The environment is not left running. Consequences, with the assumptions marked:

- ⚠️ "On demand" means the environment is **destroyed and recreated**, not paused. A paused environment still pays for
  its load balancer and storage, and (!) a stopped RDS instance is started again by AWS after seven days (confirm).
  The data survives destruction through the final snapshot (section 6), and the next create restores from it.
- ⚠️ The stateful parts may be kept while the compute is destroyed: the Cognito user pool costs nothing at this scale
  and keeps its users and groups, so only the API, the load balancer and the database are removed between sessions.
  [ADR-0016](0016-provision-aws-with-terraform.md) already separates them (`persistent/` and `compute/`).
- Creating and destroying must be one command each, rehearsed and timed, because every demonstration begins with a
  create. ⚠️ The target is to be ready within about 20 minutes (to be measured in the spike); anyone who needs to see
  the application sees a recorded demo and screenshots (the README) while it is down.
- Release acceptance tests and smoke tests run against a freshly created environment, which proves the
  reproducibility the release plan asks for every time, not once.
- The deployed-fails-closed rule matters more, not less: each create is a new chance to misconfigure, and the smoke
  test (an unauthenticated request returns 401) runs after every create.
- Costs fall to the hours it exists (about 0.07 to 0.08 USD an hour while running, approx., from the 50 to 60 USD a
  month figure), plus snapshot storage, the budget alarm and ECR images. The monthly ceiling (**50 USD**, decided 2026-10-26)
  becomes a ceiling on hours of use (about 600 hours a month at the running rate above, which is close to always-on,
  so the ceiling is generous for an on-demand build and is mainly a guard against a forgotten environment; model
  usage from Release 2 counts against it), and a forgotten running environment is the main risk, so the budget alarm
  and a scheduled reminder are part of the operations work.

### 12. The spike that settles this ADR (weeks 1 to 2, time-boxed)

Deploy a throwaway "hello" container and a static page to prove, with notes in this ADR:

1. An Express Mode service can reach an RDS instance in isolated subnets, and where its tasks run (public or
   private subnets) behind a public HTTPS endpoint.
2. Container secrets from Secrets Manager work, and the rollback behaviour on a failed deployment.
3. The default endpoint's HTTPS certificate and domain, and that CORS preflight with the `Authorization` header
   works from an Amplify-hosted page.
4. The UI can be deployed to Amplify from GitHub Actions on a tag with an approval, including the SPA fallback rule
   and the monorepo layout.
5. Terraform ([ADR-0016](0016-provision-aws-with-terraform.md)) can create all of it, including the state backend and the
   (!) items listed in that ADR.
6. Whether the default Express endpoint changes when the service is recreated, that a custom domain with an ACM
   certificate can front the service, and that a recreate restores the API at the same address within the target
   time (about 20 minutes).
7. The measured monthly cost matches the estimate.

If any of 1, 2 or 4 fails, adopt stack B for Release 1 and record why.

### 13. API routing after Releases 1 to 3 (a deferred decision, B-081)

Whether the API is also served through CloudFront (a `/petclinic/*` behaviour, so the browser sees one origin) or
stays on its own endpoint is **not decided now**, and is not a reason to change Release 1. It is decided at the start
of Release 4, before the UI moves, on these criteria:

| Criterion | Question |
|---|---|
| CORS | Is removing it worth the change, given a strict allowlist already works? |
| Authentication | Does the `Authorization` header and the token flow pass through unchanged, and does the load balancer's secret-header rule still hold? |
| Latency | What does the extra hop cost, measured against direct access? |
| Caching safety | Can every authenticated and personal response be guaranteed uncached (cache policy that never caches API paths)? A mistake here leaks personal data |
| Operational complexity | More behaviours, an origin certificate and a domain for HTTPS to the origin, more to deploy and debug |
| Cost | CloudFront requests and data, the origin domain, any extra load balancer rules |

Optionally a small, time-boxed proof of concept compares the two paths (the same requests direct and through a
CloudFront behaviour), recording latency, header handling and the cache behaviour. The default if nothing is decided
is that the API stays direct.

## Option B in brief (the fallback and the long-term target)

CloudFront in front of an S3 bucket for the UI and an ALB for `/petclinic/*` (one origin, no CORS; the API half of
this is the deferred decision above); hand-built ECS
services in private subnets; one NAT gateway (and an S3 gateway endpoint) for outbound access; HTTPS from CloudFront
to the ALB needs a domain you own for a certificate (about 12 USD a year, approx.) because the load balancer's own
AWS name cannot get one, and bearer tokens cross that hop. It gives the strongest network posture and full control,
and costs more to build and run. It is the first draft of this ADR, kept as the way forward if stack A's limits are
reached.

## Comparison

| | A: Amplify + ECS Express Mode | B: CloudFront/S3 + hand-built ECS | C: Amplify + App Runner |
|---|---|---|---|
| Available to a new account | Yes | Yes | **No** [V] |
| Matches `CLAUDE.md` (ECS/Fargate) | Yes; UI hosting differs (Amplify rather than CloudFront/S3) | Yes | App Runner is not in the stack |
| Effort in Release 1 | Low | High | (would be lowest) |
| HTTPS without owning a domain | Yes | Only for the browser hop; the origin hop needs a domain | Yes |
| Task network isolation | Public subnets, security-group restricted | Private subnets | Managed |
| Monthly cost while running (approx.) | 50 to 60 USD | 85 to 100 USD | n/a |
| Control and growth path | Normal ECS resources, can be grown into B | Full | Dead end |
| Main risk | Unverified details (secrets, rollback, subnets); less isolation | More to build in a busy release | Not available; maintenance mode |

## Alternatives considered

| Area | Alternative | Why not (now) |
|---|---|---|
| Compute | AWS App Runner | Closed to new customers [V]; see stack C |
| Compute | Amazon EKS | Large operational surface and a fixed control-plane cost; nothing here needs Kubernetes |
| Compute | AWS Lambda | JVM cold starts and connection pools make a Spring Boot API a poor fit |
| Compute | EC2 | Patching and capacity work for no gain over Fargate |
| Edge | API Gateway | Extra cost and a second layer for features not needed |
| Database | Aurora PostgreSQL Serverless v2 | Higher floor and more moving parts than RDS for one small database |
| Database | DynamoDB | The domain is relational and the code is JPA (ADR-0004) |
| Database | RDS Multi-AZ now | Doubles the database cost for availability a demonstration does not need yet |
| IaC | AWS CDK | Chosen first ([ADR-0013](0013-provision-aws-with-cdk-typescript.md)), then superseded by Terraform for recognition and learning ([ADR-0016](0016-provision-aws-with-terraform.md)) |
| CI/CD | AWS CodePipeline and CodeBuild | A second CI system next to GitHub Actions for no benefit |
| Credentials | Long-lived IAM user keys in GitHub secrets | A leaked key is a standing credential; OIDC is short-lived |
| Secrets | Parameter Store SecureString only | No rotation; weaker fit for database credentials |

## Consequences

**Positive:**
- The fastest route to a deployed, HTTPS, secured Release 1 using a managed path AWS itself recommends, with real
  ECS resources underneath, so nothing is lost if it must grow.
- Lower running cost than the hand-built stack. A domain is bought for the API (about 12 USD a year) so its address
  survives on-demand recreation.
- Reproducible and disposable: the environment is code; deployments are tagged, approved and roll back.
- The agent and API stay separately deployable (ADR-0002), and the database is reachable only from the API.

**Negative / trade-offs accepted:**
- API tasks in public subnets are a weaker network posture than private subnets, mitigated by security groups and
  to be revisited in the security review.
- Amplify Hosting is a different front-door technology from the CloudFront and S3 named in `CLAUDE.md`; if it is
  chosen, `CLAUDE.md` is updated.
- Several details are unverified until the spike; the plan accepts a short, time-boxed investigation first.
- A single-AZ database and one task mean an outage on failure; acceptable for a demo, not for production.
- Express Mode's load balancer settings are reported not to be changeable after creation (AWS's resource
  documentation, as summarised in a search result; confirm in the spike), which may force a rebuild if
  requirements change.
- Rolling back the application does not roll back the schema, which constrains migrations.

## Security implications

This ADR touches secrets, network exposure and authentication paths, so for the record:

- **Credentials:** database credentials and the agent's client secret live in Secrets Manager and reach the service as secrets;
  deployment uses OIDC with a role scoped to this repository and environment; no static cloud keys exist.
- **Exposure:** the API's load balancer and the UI's Amplify domain are the only public entry points; the database
  has no public route; security groups allow only the hop that needs each connection.
- **CORS:** the open `@CrossOrigin` is replaced by an allowlist of the UI origin before anything is deployed.
- **Fail closed:** any deployed profile refuses to start when security is disabled or authentication configuration is
  missing or invalid, and unvalidated tokens are rejected; the default of `petclinic.security.enable=false` is for local
  development only ([ADR-0009](0009-login-and-authentication-mechanism.md), "Fail closed"). A CI check and the deployed
  smoke test (an unauthenticated request returns 401) enforce it.
- **Token confidentiality:** bearer tokens travel only over HTTPS; the CSRF and XSS position is ADR-0009's.
- **Data:** owner records are personal data; encrypted in transit and at rest, absent from logs, bounded in backups;
  the demonstration uses synthetic data. The agent never receives database access.
- **Agent privileges (Release 2):** its task role can invoke the chosen models and nothing else.
- **Supply chain:** images are scanned on push; dependency, secret and image scanning in CI is
  [B-034](../backlog.md).

## Changes this implies in existing documents

- `CLAUDE.md` (infrastructure list): updated 2026-10-25 to note Express Mode, Amplify as the interim UI host,
  CloudFront and S3 as the end state, and the region.
- [05-deployment.md](../architecture/uml/05-deployment.md): redrawn for stack A on 2026-10-29; redraw again if the
  spike chooses stack B.
- [system-overview.md](../architecture/system-overview.md): Infrastructure section, once code exists.
- [performance-and-scalability.md](../architecture/performance-and-scalability.md): rows move from Open to Decided as
  releases decide them.

## Assumptions to confirm

1. ⚠️ The AWS account is new to App Runner, so stack C is unavailable; if it already used App Runner, C is possible
   but not recommended.
2. Amplify Hosting hosts the UI for Releases 1 to 3, then CloudFront and S3 (**decided 2026-10-25**).
3. Region: **`us-east-1`** (decided 2026-10-25). **The environment runs on demand, not continuously** (decided
   2026-10-26): it is created for development sessions, rehearsals and demonstrations and destroyed afterwards, so
   the 50 to 60 USD a month in section 11 applies only to the hours it exists. The monthly cost ceiling is **50 USD** (decided
   2026-10-26). ⚠️ Still open: how "on demand" is done (see section 11). (!) Confirm before Release 2 that the chosen Bedrock model is available in `us-east-1`.
4. Terraform rather than CDK (**decided 2026-10-31, accepted 2026-11-02**, [ADR-0016](0016-provision-aws-with-terraform.md); it
   supersedes the CDK choice of 2026-10-26).
5. ⚠️ Public-subnet API tasks are acceptable for Release 1.
6. ⚠️ Starting sizes and the database instance class; measured after the first deployment.
7. ⚠️ Prices, the Express Mode details marked (!), and Amplify's deployment options, all of which change.

## Revisit if

- The spike finds a blocker (secrets, rollback, subnet placement, Amplify deployment): adopt stack B.
- Release 5's security review requires private-subnet tasks, a web application firewall, or a private load balancer.
- A second environment (staging) is needed.
- The environment must run continuously (for example a reviewer needs a link that is always up); the cost proves too
  high to do that.
- Availability becomes a requirement (more tasks, Multi-AZ database).

## Sources

- AWS App Runner release notes and availability change:
  https://docs.aws.amazon.com/apprunner/latest/relnotes/welcome.html and
  https://docs.aws.amazon.com/apprunner/latest/dg/apprunner-availability-change.html
- Amazon ECS Express Mode overview: https://docs.aws.amazon.com/AmazonECS/latest/developerguide/express-service-overview.html
- Resources created by ECS Express Mode:
  https://docs.aws.amazon.com/AmazonECS/latest/developerguide/express-service-work.html
- AWS Amplify Hosting redirects and rewrites: https://docs.aws.amazon.com/amplify/latest/userguide/redirects.html
