# 16. Provision AWS with Terraform (supersedes ADR-0013)

Date: 2026-10-31

> Facts marked **(!)** are unverified and belong to the ADR-0010 spike; ⚠️ marks an assumption. Effort figures are
> judgment, not measurement. The comparison of the two tools in [ADR-0013](0013-provision-aws-with-cdk-typescript.md)
> remains the reference for the trade-offs; this ADR does not repeat it.

## Status

Accepted by the owner on 2026-11-02. The owner decided on 2026-10-31 to switch from CDK to Terraform and set the six
boundaries under "Decision"; the four clarifications requested in review (plan role and untrusted pull requests,
plan to apply in a public repository, bootstrap migration, teardown checks) are included. Supersedes
[ADR-0013](0013-provision-aws-with-cdk-typescript.md). The (!) and ⚠️ items are settled in the ADR-0010 spike.

## Context

ADR-0013 chose AWS CDK in TypeScript and named the condition for choosing Terraform instead: if the owner values
Terraform's recognition more than managed state, automatic rollback and no secrets in a state file. The owner now does,
for two reasons:

- **Recognition.** Terraform is the more widely recognized infrastructure-as-code tool, and it is the one the owner
  sees named most often in the senior software engineering listings that mention cloud computing. This is general
  industry knowledge and the owner's own observation; no listing tally is recorded here.
- **Learning.** Working through state, secrets in state, plan and apply permissions and teardown on a real system is
  a better way to learn Terraform than a tutorial. The owner writes some of the code and reviews the rest as Claude
  writes it (see "How the work is shared").

The owner's view that an AI architect role is judged on the design and its reasoning, more than on the tool, stands:
the tool changes, the architecture in ADR-0010 and the identity ADRs does not.

## Decision

Use **Terraform** for the AWS infrastructure, in `infrastructure/`. The owner's boundaries:

1. **One tool.** Terraform for all AWS infrastructure; no mixing with CDK or CloudFormation.
2. **Modular but small.** A few modules where they remove real repetition, plain resources elsewhere. No wrapper
   framework, no generic module library, no third-party registry modules (see Security implications).
3. **Secure remote state before any shared or automated deployment.** An encrypted, versioned, locked backend exists
   before CI is allowed to apply anything.
4. **CI runs `terraform fmt -check`, `validate` and `plan`; `apply` requires approval.**
5. **No credentials in Terraform code, in state outputs or in Git.**
6. **Stateful resources survive teardown of disposable compute.** Cognito and the database are never in the same
   state, or the same destroy, as the compute that can be recreated.

### Layout: separated by lifecycle

```
infrastructure/
  bootstrap/        # state bucket, GitHub OIDC provider and roles. Applied by hand with an administrator identity
  persistent/       # RDS, Cognito pool and clients, groups, secrets   (stateful: protected, rarely changed)
  compute/          # network use, ECR, ECS Express Mode service, Amplify, alarms   (disposable: destroyed and recreated)
  modules/          # only what repeats (for example the two environments' shared pieces)
  envs/             # demo.tfvars, dev.tfvars: sizes, retention, deletion behaviour, UI origin (no secrets, no account number)
```

- Each of `persistent/` and `compute/` has its **own state per environment** (separate state keys), so a `dev`
  teardown cannot touch `demo` and a `compute` destroy cannot touch the database or the user pool.
- This replaces ADR-0013's stack split (network, data, identity, registry, api, ui, observability, pipeline) with a
  split by how long things live, which is what boundary 6 needs. ⚠️ Where the VPC and ECR live (the network is shared
  and cheap, ECR holds images that CI rebuilds) is settled in the spike; the default is the VPC in `persistent/`
  and ECR in `compute/` with force-delete.
- `compute/` reads what it needs from `persistent/` through data sources or Parameter Store values, ⚠️ not through
  `terraform_remote_state`, which would give the compute role read access to the persistent state and everything in it.

### State backend

- An S3 bucket created by `bootstrap/`: encryption on, versioning on, public access blocked, TLS required by bucket
  policy, access limited to the deploy roles and the owner. ⚠️ SSE-S3 rather than a KMS key (no monthly key charge); a
  key is added if the security review wants key-level audit.
- Locking: (!) S3-native locking (`use_lockfile`) in a recent Terraform (believed 1.10 or later) is confirmed in the
  spike; otherwise a DynamoDB lock table (small cost).
- **Bootstrap migration.** `bootstrap/` creates the bucket, so it is first applied with local state by the owner's
  administrator identity, then moved into the bucket:
  1. Add the `s3` backend block without the bucket name (backend blocks cannot use variables); the name is passed with
     `-backend-config` from an untracked file, so no account number is committed.
  2. `terraform init -migrate-state` copies the state to the key `bootstrap/terraform.tfstate`.
  3. Verify before deleting anything: the object exists with a version in S3, `terraform state list` matches what was
     applied, and `terraform plan` shows no changes.
  4. Cleanup: delete the local `terraform.tfstate`, its `.backup` and `.terraform/`. They are untracked
     (`*.tfstate*` and `.terraform/` in `.gitignore`) and are treated as sensitive until deleted.
  5. From then on `bootstrap/` is changed only by hand, with the administrator identity. The plan and apply roles are
     denied the `bootstrap/` state key, and the bucket carries `prevent_destroy`.
- State is treated as a secret store (see Security implications).

### Pipeline

- Pull request: `fmt -check`, `validate`, `tflint` and a policy scan, then `plan` using a **read-only** role assumed
  through OIDC.
- Apply: a release tag or a manual run, behind the GitHub `demo` environment's reviewer gate, using a **separate apply
  role** with a permission boundary. It applies the saved plan that was reviewed, not a fresh one.
- Both roles trust only this repository and, for apply, only the `demo` environment. No long-lived keys.
- ⚠️ `tflint` and one scan tool (`trivy config` or `checkov`) replace `cdk-nag`. They are new CI dependencies; the choice
  of one is made in the spike and explained then.
- Provider and Terraform versions are pinned, and `.terraform.lock.hcl` is committed.

### The plan role, and plan to apply in a public repository

The workflows are written in the spike; these are the rules they must meet.

**Plan role (read-only).** Assumed through OIDC by pull-request workflows. It may:
- read the AWS configuration of the services in use (`Describe`, `List` and `Get` actions for the services the stacks
  create), but **not** read secret values (`secretsmanager:GetSecretValue` and encrypted Parameter Store reads are
  denied);
- read the state objects of `persistent/` and `compute/` (`s3:GetObject`, `s3:ListBucket` on those keys only), and
  nothing under `bootstrap/`;
- write nothing to state. Pull-request plans run with `-lock=false`, since they are advisory and must not need write
  access to state (!).

**Untrusted pull requests.** A plan runs the pull request's own Terraform code, which could try to read or print state
(which can hold the Cognito agent client secret), so:
- the workflow uses the `pull_request` event and never `pull_request_target`; fork pull requests receive no OIDC token (!)
  and the repository setting that requires approval before workflows from outside contributors run is on;
- the plan role's trust names this repository and the `pull_request` subject only; it cannot be assumed from a fork, a tag
  or another repository;
- anyone with write access to the repository can therefore read the plan role's state. That is the trust boundary: no
  collaborators with write access, and the `main` ruleset stays on. The spike tries to keep secrets out of state, which
  would shrink what that access reveals.

**Plan to apply.**
- A pull-request plan is advisory and is not saved. Its log shows only each resource address and action (create, update,
  replace, destroy), from `terraform show -json`, never attribute values.
- A release run saves the plan (`terraform plan -out`) **to a private S3 location**, not to a GitHub artifact and not to
  the log: a prefix of the state bucket keyed by commit, encrypted, versioned, with an expiry of a few days. A GitHub
  artifact in a public repository is downloadable by anyone, and a plan file holds sensitive values in plain text.
  The prefix is writable by the plan role for that prefix only and readable by the apply role and the owner.
- The `apply` job runs in the `demo` environment after the reviewer approves the redacted summary (the owner can read
  the full plan locally with their own credentials). It downloads that plan, checks that it belongs to the tagged commit,
  and applies it. Terraform rejects a saved plan if the state has changed since (!), so a stale plan fails and is
  re-planned.
- No `TF_LOG`, no `plan` output uploaded as an artifact, the account number masked in logs.

### Credentials and secrets

- No keys, passwords or client secrets in code, `.tfvars`, outputs or Git. Variables that hold a secret are
  `sensitive`; no output exposes one.
- The database credential is the RDS-managed master secret (`manage_master_user_password`); (!) confirm the password
  value never lands in state, only the secret's ARN.
- The agent's confidential client secret is generated by Cognito and so lands in state. Options: ⚠️ accept it, with the
  state bucket protected as a secret store (the default); use write-only or ephemeral arguments if the provider supports them
  for this resource (!); or create the secret out of band and reference it, as ADR-0013 assumption 5 allowed. Decided in
  the spike.

### Preserving stateful resources on teardown

- `persistent/` resources carry `prevent_destroy`, plus the service's own protection: RDS deletion protection and a
  final snapshot, the Cognito pool's deletion protection active.
- The teardown script runs `terraform destroy` for `compute/` only, after the owner confirms the environment name.
  Destroying `persistent/` is a separate, deliberate step: protections lifted by hand first, never from CI.
- Every resource is tagged `project`, `environment`, `release` and `layer` (`persistent` or `compute`; default tags on
  the provider), so the checks below can tell the two apart.
- **Compute teardown check** (the common case; the environment stays):
  - the environment name was confirmed, and only `compute/` was destroyed;
  - `terraform state list` for `compute/` is empty, and no resources tagged with that environment and `layer=compute`
    remain (service, load balancer, tasks, ECR repositories, Amplify app, alarms);
  - the persistent side is intact: the database is available, the Cognito pool exists with deletion protection on, and a
    `persistent/` plan shows no changes.
- **Full environment teardown check** (rare, deliberate; the environment is retired):
  - compute teardown first, then `persistent/` after the owner lifts its protections by hand and confirms the
    final database snapshot exists;
  - resources tagged with `project` and the environment must be none, with three expected exceptions: the final snapshot
    (kept on purpose), secrets awaiting their deletion window (!), and the shared `bootstrap/` pieces (state bucket,
    OIDC roles), which belong to the account and are not part of any one environment;
  - the environment's state keys are empty or removed.

## How the work is shared

The owner writes some of the Terraform and reviews the rest as Claude writes it, to learn the points where Terraform
differs from CDK. Which parts the owner writes is chosen per task. ⚠️ A suggested first split: the owner writes
`bootstrap/` (state bucket and locking: the most instructive part), Claude writes the first `compute/` pieces while
the owner reviews. Learning time is expected to lengthen the infrastructure work (see Effort).

## Effort and schedule

ADR-0013 estimated 9.5 to 12.5 focused days for CDK and 10.5 to 14 for Terraform. Add learning time for the parts the
owner writes. ⚠️ A realistic planning figure is 12 to 16 days. The release dates are to be kept as far as possible
but may move for a justified reason (owner, 2026-10-31); if the spike or this learning curve moves a date, the reason is
recorded in [the roadmap](../roadmap.md) when it happens. The ADR-0010 spike now proves Terraform, not CDK.

## What changed elsewhere (reconciled 2026-11-02)

ADR-0013 (status: superseded); ADR-0010 sections 3, 7, 8, the spike item 5, alternatives and assumption 4; ADR-0009 and
ADR-0015 (references to the CDK stacks); backlog B-010; the roadmap (ADR list, decisions, cost story); project status;
README; `docs/architecture/uml/05-deployment.md`. `CHANGELOG.md` and `CLAUDE.md` did not name CDK. The identity spike
record (`docs/spikes/identity-spike.md`) still mentions ADR-0013 as it was written and is left as history.

## Security implications

- **State is a secret store.** It will hold the Cognito agent client secret unless the spike finds a way around it, and
  resource attributes generally. The bucket is encrypted, versioned, private and reachable only by the two deploy roles
  and the owner; state is never committed or printed.
- **Deploy roles are the highest-value credentials.** With Terraform the apply role holds the resource permissions
  directly, which is broader than CDK's "assume the bootstrap roles". Hence the read-only plan role, the separate
  gated apply role, the permission boundary, and the trust restricted to this repository and the `demo` environment.
- **This repository is public.** Workflow logs are public, so a `plan` shows resource names, ARNs and the account number.
  Plans run for this repository's own branches only, never from a fork; the account number is masked in logs; saved
  plans never go to artifacts (see "The plan role, and plan to apply in a public repository"). (!) Confirm what a plan
  prints for `sensitive` values.
- **Supply chain.** Only the official AWS provider and HashiCorp's own tooling, versions pinned, lock file committed.
  No registry modules from third parties.
- **Drift and manual changes.** A scheduled `plan` that reports drift is an option for a later release. ⚠️ Not built now.

## Alternatives considered

| Alternative | Why not |
|---|---|
| Stay with CDK (ADR-0013) | Sound on its own terms; the owner's recognition and learning goals outweigh its advantages |
| CDK and Terraform together | Two tools and two state models; excluded by boundary 1 |
| OpenTofu | Same language and workflow, open-source licence, built-in state encryption (!). Not chosen: the listings the owner targets name Terraform. Terraform's licence (BSL since 1.6) does not restrict this use. ⚠️ |
| Terraform Cloud / HCP for state | A hosted state service is another account and cost for no need at this size |
| One root module for everything | Simplest, but a destroy could reach the database and user pool; excluded by boundary 6 |

## Consequences

**Positive:** the tool the target listings name; the project exercises state, secrets, role separation and teardown in
practice; lifecycle-based roots make the "destroy compute, keep data" rule structural; `terraform plan` is a clear review artifact.

**Negative / accepted:** state to host and protect, with secrets in it; no automatic rollback; a broader apply role than
CDK needed; extra CI tools; learning time on the schedule; the earlier CDK comparison work is history, not reuse.

## Assumptions to confirm

1. Terraform rather than CDK (owner, 2026-10-31); the six boundaries (owner, 2026-10-31).
2. Recognition is the main reason for the switch (owner, 2026-10-31); no job-listing tally is kept.
3. ⚠️ Roots split into `bootstrap/`, `persistent/` and `compute/`; the VPC and ECR placement is settled in the spike.
4. (!) S3-native state locking; (!) write-only or ephemeral arguments for the two secrets; (!) the RDS-managed password
   stays out of state; (!) the AWS provider can create an ECS Express Mode service and accept its secrets.
5. ⚠️ SSE-S3 for state; `tflint` and one scan tool in CI.
6. ⚠️ 12 to 16 days for the infrastructure work, including learning time.
7. (!) Fork pull requests get no OIDC token; plan with `-lock=false` works for a read-only role; Terraform refuses a stale
   saved plan; an S3 lifecycle rule can expire saved plans; the exact permission list for the plan role (set in the
   spike, from what a plan actually calls).

## Revisit if

- The provider cannot create Express Mode resources (use stack B in ADR-0010).
- State cannot be kept free of the agent client secret and the owner will not accept that exposure.
- A second AWS account or a staging environment is added.
- The learning curve moves a release date more than the roadmap can absorb.
