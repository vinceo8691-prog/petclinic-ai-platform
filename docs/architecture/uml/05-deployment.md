# Deployment (AWS)

How the system is meant to run for Releases 1 to 3, as proposed in
[ADR-0010](../../adr/0010-aws-deployment-architecture.md) (stack A; Proposed until its spike) and
[ADR-0016](../../adr/0016-provision-aws-with-terraform.md) (infrastructure as code with Terraform, in `bootstrap/`,
`persistent/` and `compute/` roots).
**Nothing here exists yet**: there is no infrastructure code and the applications run only locally
(`./mvnw spring-boot:run`, `npm run dev`). The environment is created and destroyed on demand. From Release 4
the UI moves to CloudFront and S3 and the API stays where it is
([ADR-0015](../../adr/0015-host-the-ui-on-amplify-then-cloudfront-and-s3.md)).

```mermaid
flowchart TB
    user["Clinic staff browser"]

    subgraph aws["AWS account, us-east-1"]
        amp["Amplify Hosting<br/>petclinic-ui build output"]
        cognito["Amazon Cognito<br/>user pool, hosted login<br/>(kept when compute is destroyed)"]
        bedrock["Amazon Bedrock<br/>models, via task role"]

        subgraph vpc["VPC, two AZs"]
            subgraph pub["Public subnets"]
                alb["Express Mode load balancer<br/>HTTPS, custom API domain"]
                subgraph cluster["ECS cluster, Fargate (Express Mode)"]
                    apisvc["Service: spring-petclinic-rest<br/>port 9966, context path /petclinic"]
                    agentsvc["Service: petclinic-ai-agent<br/>(Release 2)"]
                end
            end

            subgraph data["Isolated data subnets, no internet route"]
                rds[("RDS PostgreSQL<br/>single-AZ")]
            end
        end

        ecr["ECR<br/>container images"]
        sm["Secrets Manager"]
        ps["Parameter Store"]
        cw["CloudWatch<br/>logs, alarms"]
    end

    user -->|HTTPS| amp
    user -->|"HTTPS, bearer token"| alb
    user -.->|"hosted login"| cognito
    alb --> apisvc
    alb -.-> agentsvc
    agentsvc -.->|"REST"| apisvc
    apisvc -.->|"token keys"| cognito
    apisvc -->|"JDBC"| rds
    agentsvc -.->|"egress, public endpoint"| bedrock
    apisvc -.-> sm
    apisvc -.-> ps
    agentsvc -.-> sm
    agentsvc -.-> ps
    apisvc -.->|"logs"| cw
    agentsvc -.->|"logs"| cw
    ecr -.->|"image pull"| cluster

    classDef target stroke-dasharray: 5 5
    class amp,cognito,bedrock,alb,apisvc,agentsvc,rds,ecr,sm,ps,cw target
```

## Elements

| Element | Purpose | Notes |
|---|---|---|
| Amplify Hosting | Serve the React build over HTTPS (Releases 1 to 3) | Built in GitHub Actions and pushed on a tag with approval (to verify in the spike) |
| Express Mode load balancer | The API's public entry point, at a custom domain | Tasks run in public subnets, but their security group admits only the load balancer; no NAT gateway |
| ECS Fargate services (Express Mode) | One service per application, scaled independently ([ADR-0002](../../adr/0002-separate-ai-agent-from-ui-and-rest-api.md)) | Images built with Jib (already configured for the API) |
| RDS PostgreSQL | System of record | Single-AZ; reachable from the API's security group only, not the agent's; final snapshot on teardown |
| Amazon Cognito | Employees, groups, hosted login ([ADR-0009](../../adr/0009-login-and-authentication-mechanism.md)) | A stateful stack kept when the compute is destroyed |
| Amazon Bedrock | The agent's models (Release 2) | Public endpoint with the task role; a VPC interface endpoint is a costed alternative |
| Secrets Manager | The database credential and the agent's Cognito client secret | No signing key and no model key of ours; injected as secrets by the execution role |
| Parameter Store | Non-secret config such as the active profile, the UI origin for CORS, log levels | |
| CloudWatch | Logs, metrics from Actuator, alarms | |

## Things to settle before building

- The agent's call to the API goes through the load balancer's private address or ECS Service Connect;
  decided in Release 2.
- Deployed configuration must fail closed (security is on unless the explicit `local` profile turns it off)
  and must not use the in-memory `h2` profile, which reloads seed data on every restart.
- Agent and API must be rolled out together when a REST contract changes, or the API versioned.
- Whether Express Mode can place tasks in private subnets, accept a custom domain, and take container secrets are
  open questions for the spike (ADR-0010 section 12).
