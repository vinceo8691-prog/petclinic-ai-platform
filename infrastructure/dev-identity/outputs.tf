# None of these is a secret. The UI needs the login domain and the SPA client id; the backend needs the issuer and the
# SPA client id (`petclinic.security.issuer-uri` and `petclinic.security.spa-client-id`).

output "user_pool_id" {
  value = aws_cognito_user_pool.dev.id
}

output "issuer_uri" {
  description = "Backend setting petclinic.security.issuer-uri"
  value       = "https://cognito-idp.${var.region}.amazonaws.com/${aws_cognito_user_pool.dev.id}"
}

output "spa_client_id" {
  description = "UI sign-in requests and backend setting petclinic.security.spa-client-id"
  value       = aws_cognito_user_pool_client.spa.id
}

output "login_domain_url" {
  description = "Base address of the hosted login: /oauth2/authorize, /oauth2/token and /logout are under it"
  value       = "https://${aws_cognito_user_pool_domain.dev.domain}.auth.${var.region}.amazoncognito.com"
}

output "callback_url" {
  value = local.callback_url
}

output "logout_url" {
  value = local.logout_url
}
