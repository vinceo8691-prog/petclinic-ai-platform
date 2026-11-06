# 13. Provision AWS with AWS CDK in TypeScript (Terraform considered)

Date: 2026-10-26

> Settles the "CDK or Terraform" question that [ADR-0010](0010-aws-deployment-architecture.md) section 8 left open
> (B-010). Facts marked **(!)** are unverified and belong to the ADR-0010 spike; ⚠️ marks an assumption. Effort
> figures are judgment, not measurement.

## Status

**Superseded by [ADR-0016](0016-provision-aws-with-terraform.md) (2026-11-02): the owner chose Terraform, for its
recognition and to learn it. The comparison below remains the reference for the trade-offs.** Originally accepted by the
owner on 2026-10-26: CDK rather than Terraform, TypeScript rather than Java, one AWS account for both
environments. The (!) items stay open until the ADR-0010 spike; if one fails, see "Revisit if".

## Context

Release 1 needs reproducible, destroyable infrastructure: a VPC, RDS PostgreSQL, an ECS Express Mode service, Amplify
Hosting, a Cognito user pool, Secrets Manager entries, ECR, CloudWatch alarms, a budget, and the IAM role GitHub uses to
deploy (ADR-0010). It is one region (`us-east-1`), one application, about 60 to 80 resources, built and operated by one
person with Claude Code's help. The ADR-0010 spike must also prove the chosen tool can create all of it.

## Decision

Use **AWS CDK v2 in TypeScript**, in `infrastructure/`. Terraform is the only credible alternative and is compared
below; it is not rejected for being bad, but CDK fits this project better on five points.

## CDK or Terraform, for PetClinic

| | AWS CDK (TypeScript) | Terraform |
|---|---|---|
| Engine and state | CloudFormation; AWS keeps the state, nothing to host | State file you must host (S3 bucket, locking) and protect |
| Secrets in state | Resolved by CloudFormation at deploy time; no state file to leak | Secret values land in plaintext in the state; the state bucket becomes a secret store |
| Failed deployment | CloudFormation rolls the stack back automatically | A failed `apply` can leave a partial result to repair by hand |
| Preview | `cdk diff` (also shows IAM and security group changes) | `terraform plan` (equally good, arguably clearer) |
| Express Mode support | CloudFormation resource type exists **(!)**; CDK L2 constructs probably not, so use L1 (`Cfn*`) classes | Provider support documented in ADR-0010 |
| Cognito, RDS, VPC, IAM, ECR, Amplify | Mature L2 constructs (Amplify partly L1) | Mature |
| Least-privilege IAM | `grant*` methods generate scoped policies; `cdk-nag` checks them | Hand-written policy documents |
| Language and tests | TypeScript, already in the toolchain; unit tests with Jest | HCL; tests with `terraform test` or external tools |
| Recognition | Less common in job listings | The most widely recognized IaC skill |
| Maintenance | `aws-cdk-lib` and Node upgrades | Provider and Terraform version upgrades; state migrations |

Terraform wins on recognition and plan readability. CDK wins on managed state, automatic rollback and no secrets in
a state file, which matter most for a one-person project with a login system. ⚠️ If portfolio recognition of
Terraform matters more to the owner than those three, choose Terraform; everything else in this ADR carries over.

### TypeScript CDK, not Java CDK

Both are supported (Java through the jsii bridge). Choose **TypeScript** because it is CDK's native language (all
documentation, examples and Claude Code's training data are TypeScript first; Java examples lag and errors arrive
through a generated layer), Node is already required for the UI, and `infrastructure/` is a few hundred lines that do
not share code with the Spring applications. Java would add a third Maven build and a JVM start per `cdk synth`
for no reuse. The cost is a second language in the repository for the person who knows Java best; the code is
declarative and small enough that this is acceptable.

## Directory structure

```
infrastructure/
  bin/petclinic.ts            # entry point: reads the environment name, instantiates the stacks
  lib/
    network-stack.ts          # VPC, subnets, security groups
    data-stack.ts             # RDS, its managed secret          (stateful: retained, protected)
    identity-stack.ts         # Cognito pool, clients, groups    (stateful: retained, protected)
    registry-stack.ts         # ECR repositories
    api-stack.ts              # ECS Express Mode service, task role
    ui-stack.ts               # Amplify app
    observability-stack.ts    # alarms, log retention, budget
    pipeline-stack.ts         # GitHub OIDC provider and deploy role
  config/                     # typed per-environment settings: demo.ts, dev.ts
  test/                       # Jest assertion tests and cdk-nag checks
  scripts/                    # teardown and orphan-check helpers
  cdk.json  package.json  tsconfig.json
```

Stateful resources live in their own stacks so that an application redeploy or a failed API stack never touches the
database or the user pool. Stack dependencies run network, then data and identity, then registry, then api and ui.

## Environments

- One codebase, one typed config object per environment, selected with `cdk deploy -c env=demo`. The config holds
  sizes, retention, deletion behavior and the UI origin; **no secret and no account number is committed**.
- **`demo`** is the production-like environment shown in the portfolio: deletion protection, termination protection,
  7-day backups, final snapshot on teardown, `RemovalPolicy.RETAIN` on data and identity.
- **`dev`** is created on demand to rehearse changes and the teardown: smaller sizes, no deletion protection,
  `RemovalPolicy.DESTROY`, destroyed after use.
- Environments never share a user pool, database or secret, and every resource is tagged `project`, `environment`
  and `release` (ADR-0010 section 11). ⚠️ Both live in one AWS account separated by stack-name suffix and tags,
  because a second account is more setup than a one-person project needs; the Release 5 security review can revisit it.

## IAM and secrets

- **Deployment identity:** GitHub Actions assumes one role through OIDC, trusted only for this repository and the
  `demo` environment. That role can do one thing: assume the CDK bootstrap roles (file publishing, deploy, lookup).
  The bootstrap itself (`cdk bootstrap`) and the creation of the OIDC role are run once, manually, with an
  administrator identity, and never from CI. No long-lived keys exist anywhere.
- **Runtime identities:** the API task role can read its own secrets and write its own logs; later the agent task
  role can invoke the chosen models and nothing else. Policies come from `grant*` methods or are written out with
  named resources, never `Resource: "*"` unless an AWS action requires it, and then with a comment saying why.
  `cdk-nag` runs in CI and fails the build on new findings.
- **Secrets:** the database credential is the RDS-managed master secret; the agent's machine-client secret is stored in
  Secrets Manager, not in code, config or CDK context. Services receive secrets as container secrets by reference
  **(!)** confirm in the spike that Express Mode accepts them. **(!)** Confirm how the agent client secret reaches
  Secrets Manager without being readable in the CloudFormation template or console; if it cannot, create that one secret
  out of band and have the stack reference it by name.
- Security implication: the CI deploy role is the highest-value credential in the project, because it can change
  every other control. Its trust policy and the reviewer gate on the `demo` environment are therefore reviewed like
  application authorization code.

## Deployment, rollback and cleanup

**Deploy.** A release tag starts the workflow: build and push images, `cdk synth`, `cdk diff` (attached to the run),
the approval gate on the `demo` environment, `cdk deploy --all`, then the smoke tests against the live URL (including
"unauthenticated request returns 401").

**Rollback.**
- Infrastructure: CloudFormation rolls back a failed stack update on its own. A bad but successful change is
  reverted by redeploying the previous tag.
- Application: redeploy the previous image tag (the tag is a parameter, never `latest`). The database schema does
  **not** roll back, so Flyway migrations stay backward compatible (ADR-0010 section 6).
- UI: redeploy the previous Amplify build.
- Stateful stacks are changed rarely, with `cdk diff` reviewed for replacement ("must be replaced") before approval.

**Cleanup.** `scripts/teardown` runs `cdk destroy` in reverse dependency order, after the owner confirms the
environment name:
1. `ui`, `api`, `observability`, `registry` (ECR repositories use empty-on-delete).
2. `data` (final snapshot is taken) and `identity` (the pool's deletion protection is lifted first, deliberately).
3. `network`.
4. The orphan check queries resources tagged `project=petclinic` and the environment, and must return nothing.
The CDK bootstrap stack and the OIDC role are left (no running cost) unless the whole account is retired.
**(!)** Confirm that everything Express Mode creates is removed by deleting its stack; if some resources outlive
it, the teardown script removes them and the spike records which.

## Estimated effort (focused days, Claude-assisted)

These cover the infrastructure code only; the identity tasks in the separate estimate are counted separately, and
Cognito's 1.5 to 2 days there is the same work as `identity-stack.ts` here.

| Work | CDK | Terraform |
|---|---|---|
| Project setup, bootstrap, config, CI plumbing | 1 | 1.5 (adds the state bucket and locking) |
| Network and data stacks | 1.5 to 2 | 1.5 to 2 |
| Identity stack | 1.5 to 2 | 1.5 to 2 |
| Registry, API (Express Mode), pipeline role | 2 to 3 | 2 to 3 |
| UI (Amplify) | 1 to 1.5 | 1 to 1.5 |
| Observability, budget | 1 | 1 |
| Tests and `cdk-nag` (or equivalent policy checks) | 1 | 1 to 1.5 |
| Runbook: deploy, rollback, teardown rehearsal | 0.5 to 1 | 0.5 to 1 |
| **Total** | **9.5 to 12.5** | **10.5 to 14** |

**Maintenance:** about half a day a month for either, plus a release-time `cdk diff` or `plan` review. CDK's recurring
cost is keeping `aws-cdk-lib` and Node current; Terraform's is provider upgrades and guarding the state bucket.
The difference is within the error of these estimates. The decision rests on state and secrets handling, not effort.

## Consequences

**Positive:** no state backend to host or protect; automatic stack rollback; `cdk diff` and `cdk-nag` catch IAM
and security-group changes in review; the infrastructure is tested like code.

**Negative / accepted:** CDK is less recognized than Terraform; Express Mode and Amplify may be L1 constructs only,
so parts read like raw CloudFormation; two languages in the repository; CloudFormation can be slow and terse in its
errors.

## Alternatives considered

| Alternative | Why not |
|---|---|
| Terraform | See the table; the honest runner-up. Chosen instead if the owner values recognition over managed state |
| CDK in Java | See above |
| CloudFormation YAML by hand | CDK generates it with far less repetition |
| Console clicks | Not reproducible, contradicts ADR-0010's "recreatable from code" |
| Pulumi / SST | Another tool and state model for no gain here |

## Assumptions to confirm

1. CDK rather than Terraform (confirmed 2026-10-26, B-010).
2. TypeScript rather than Java (confirmed).
3. One AWS account, environments separated by naming and tags (confirmed; Release 5 may revisit).
4. (!) CDK or CloudFormation can create an Express Mode service, and the service can take Secrets Manager secrets.
5. (!) The agent client secret can reach Secrets Manager without being readable in the template.
6. Effort figures are estimates; the first deployment will replace them.

## Revisit if

- The spike shows CloudFormation cannot create Express Mode resources (use Terraform or stack B).
- A second AWS account or a staging environment is added.
- The CI deploy role needs broader rights than assuming the bootstrap roles.
