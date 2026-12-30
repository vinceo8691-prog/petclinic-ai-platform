# A disposable Cognito user pool for local development of the login screens (B-006).
#
# It exists so the UI's hosted login and PKCE flow, and the backend's validation of real Cognito tokens, can be tried
# from a developer machine with `localhost` redirect URIs. ADR-0009 allows `localhost` redirects only in a development
# pool, never in the deployed one. Settings follow ADR-0009: a public client, the authorization code flow only, a
# 15 minute access token, no refresh token used, admin-created users only, hosted login.
#
# Nothing here is secret: a public client has no secret, and users are created by scripts/create-test-users.sh, so no
# password is ever in this code or in the Terraform state.

data "aws_caller_identity" "current" {}

locals {
  groups        = ["ADMIN", "OWNER_ADMIN", "VET_ADMIN"]
  domain_prefix = "${var.domain_prefix}-${substr(sha256(data.aws_caller_identity.current.account_id), 0, 6)}"
  callback_url  = "${var.ui_origin}${var.callback_path}"
  logout_url    = "${var.ui_origin}${var.logout_path}"
}

resource "aws_cognito_user_pool" "dev" {
  name                = "petclinic-dev-identity"
  user_pool_tier      = "ESSENTIALS"
  mfa_configuration   = "OFF"      # synthetic test users only; enable MFA before any real employee signs in (ADR-0009)
  deletion_protection = "INACTIVE" # a disposable pool must be destroyable with one command

  admin_create_user_config {
    allow_admin_create_user_only = true
  }

  password_policy {
    minimum_length                   = 12
    require_lowercase                = true
    require_uppercase                = true
    require_numbers                  = true
    require_symbols                  = true
    temporary_password_validity_days = 1
  }
}

# The group names are the roles the backend maps: ADMIN -> ROLE_ADMIN, OWNER_ADMIN -> ROLE_OWNER_ADMIN, and so on.
resource "aws_cognito_user_group" "role" {
  for_each     = toset(local.groups)
  name         = each.value
  user_pool_id = aws_cognito_user_pool.dev.id
  description  = "Maps to ROLE_${each.value} in the API"
}

resource "aws_cognito_user_pool_domain" "dev" {
  domain       = local.domain_prefix
  user_pool_id = aws_cognito_user_pool.dev.id
}

resource "aws_cognito_user_pool_client" "spa" {
  name         = "petclinic-spa-dev"
  user_pool_id = aws_cognito_user_pool.dev.id

  # Public client: the browser cannot keep a secret. Protection rests on PKCE sent by the UI, exact redirect URIs and
  # no other grant (ADR-0009 decision 2). Cognito cannot enforce PKCE.
  generate_secret = false

  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_flows                  = ["code"]
  allowed_oauth_scopes                 = ["openid"]
  supported_identity_providers         = ["COGNITO"]
  callback_urls                        = [local.callback_url]
  logout_urls                          = [local.logout_url]

  # Cognito needs at least this flow. No password flow is enabled.
  explicit_auth_flows = ["ALLOW_REFRESH_TOKEN_AUTH"]

  # One answer for a wrong username and a wrong password (no account enumeration).
  prevent_user_existence_errors = "ENABLED"
  enable_token_revocation       = true

  # 15 minute access token. A refresh token is issued with the authorization code but the UI discards it; its
  # validity is the minimum Cognito allows, 60 minutes (ADR-0009 decision 3).
  access_token_validity  = 15
  id_token_validity      = 15
  refresh_token_validity = 60

  token_validity_units {
    access_token  = "minutes"
    id_token      = "minutes"
    refresh_token = "minutes"
  }
}
