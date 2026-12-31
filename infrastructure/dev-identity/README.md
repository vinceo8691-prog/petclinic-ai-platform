# dev-identity: a disposable Cognito pool for local development

A Cognito user pool with `localhost` redirect URIs, so the login screens (B-006) and the backend's token validation can be
tried against real Cognito from a developer machine. ADR-0009 allows `localhost` redirects only in a development pool,
never in the deployed one. It follows [ADR-0016](../../docs/adr/0016-provision-aws-with-terraform.md): it is separate from
the deployed environment, and a destroy here cannot touch anything else.

Creates six resources: the pool, the groups `ADMIN`, `OWNER_ADMIN` and `VET_ADMIN`, a hosted login domain and a public SPA
app client. Cost: 0 USD at this size (Essentials tier, no running servers).

## Use

```sh
cd infrastructure/dev-identity
terraform init
terraform plan
terraform apply                                  # creates the pool
scripts/create-test-users.sh "$(terraform output -raw user_pool_id)"
terraform output                                 # the values the UI and the backend need
terraform destroy                                # removes the pool and its users
```

The user script is safe to run again: a confirmed user is left alone and keeps its saved password. A user left half-made by an
earlier failure gets a new password, appended as a new line (the last line for a user is the current one). On Linux and macOS
the script is executable; on Windows run it with `bash scripts/create-test-users.sh ...`. The `chmod` and `umask` protection of
the credentials folder has no effect in Git Bash on Windows, so there the file is only as private as your home folder.

Needs AWS credentials for us-east-1 with permission to manage Cognito user pools.

## What each side takes from the outputs

| Output | UI | Backend |
|---|---|---|
| `login_domain_url` | yes | no |
| `spa_client_id` | yes | yes (`petclinic.security.spa-client-id`) |
| `issuer_uri` | no | yes (`petclinic.security.issuer-uri`) |

`callback_url` and `logout_url` are registered on the client and must equal what the UI uses. The defaults are
`http://localhost:5173/callback` and `http://localhost:5173/`; change `ui_origin` or `callback_path` here and in the UI together.

## Security

- No secret is in this code or in the state: the client is public and the users' passwords are made by the script and written
  to `~/.petclinic-dev-identity/credentials.txt`, outside the repository. State is local (`*.tfstate` is git-ignored) and holds
  only ids.
- Users are synthetic and MFA is off. Do not put a real person in this pool.
- PKCE cannot be enforced by Cognito; it rests on the UI always sending it (ADR-0009 decision 2).
- Folding this into `persistent/` as the `dev` environment, with remote state, is part of the later infrastructure work.
