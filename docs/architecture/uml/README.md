# Architecture diagrams (UML, Mermaid)

Diagrams are Mermaid code blocks, so they render on GitHub and in IntelliJ's Markdown preview
and diff cleanly in pull requests. Edit the text, not an image.

| Diagram | File | Answers |
|---|---|---|
| System context | [01-system-context.md](01-system-context.md) | Who and what the system talks to |
| Components | [02-components.md](02-components.md) | What each service is responsible for and depends on |
| Sequences | [03-sequences.md](03-sequences.md) | How an owner search and an AI tool call execute |
| Security | [04-security.md](04-security.md) | Authentication, RBAC, IAM, trust boundaries |
| Deployment | [05-deployment.md](05-deployment.md) | How the system runs on AWS |

## Current state vs. target

Per [system-overview](../system-overview.md), only `spring-petclinic-rest` and part of
`petclinic-ui` exist today. The agent is an empty scaffold and there is no infrastructure code.
Every diagram therefore marks elements as:

- **Built**: solid border, exists in the repository now.
- **Target**: dashed border, intended by `CLAUDE.md` and the ADRs but not built.

Keep that distinction when updating: move an element from target to built in the same PR that
implements it.

## Assumptions to confirm

These choices are not recorded anywhere in the repo; the diagrams assume them. Correct them here
and in the diagrams if they are wrong.

1. **LLM provider** is Amazon Bedrock, reached from the agent with its task role (the model provider ADR,
   0012, is still to be written; see the roadmap).
2. **Identity** is a token, never a password: the employee signs in through Amazon Cognito's hosted login
   ([ADR-0009](../../adr/0009-login-and-authentication-mechanism.md), accepted), the UI holds a short-lived
   token in memory and asks the API for a short-lived delegation grant that it gives to the agent as an
   opaque handle; the backend checks the grant and caps the agent. The agent never receives the employee's
   token or password. See [ADR-0007](../../adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) decision 1
   (amendment 9).
3. **The agent never writes.** It returns a proposal under a closed contract; the UI shows the
   exact change and executes the confirmed write with the employee's own token (ADR-0007,
   Accepted and amended).
4. **Concurrency and audit:** the confirm-time comparison is the demo fallback; `@Version` with
   `ETag` / `If-Match` is a production gate. The audit record is structured logging, not
   verified evidence (ADR-0007 decisions 5 and 9). Security failures answer 401 or 403 through
   one path ([ADR-0008](../../adr/0008-security-failures-answer-401-or-403-as-problemdetail.md)).
5. **Database** on AWS is single-AZ RDS PostgreSQL (the `postgres` Spring profile exists).
6. **Routing**: the UI is served by Amplify Hosting (Releases 1 to 3, then CloudFront and S3) and the API is
   reached directly at its own custom domain on the Express Mode load balancer, with a strict CORS allowlist
   ([ADR-0010](../../adr/0010-aws-deployment-architecture.md), [ADR-0015](../../adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md)).
7. **Network**: Fargate tasks in public subnets that admit only the load balancer, RDS in isolated subnets,
   no NAT gateway (ADR-0010; private-subnet tasks are revisited in the Release 5 security review).
8. **CI/CD identity**: deployments use a role that GitHub Actions assumes through OpenID Connect
   (no long-lived AWS keys), with permission to push images and update ECS services but not to
   read secret values. See the IAM table in [04-security.md](04-security.md).
