variable "region" {
  description = "AWS region. ADR-0010 fixes us-east-1."
  type        = string
  default     = "us-east-1"
}

variable "ui_origin" {
  description = "Origin of the UI dev server. The Vite dev server in petclinic-ui listens on port 5173."
  type        = string
  default     = "http://localhost:5173"
}

variable "callback_path" {
  description = "Path where the UI receives the sign-in result (the authorization code). The login screens (B-006) must use the same path."
  type        = string
  default     = "/callback"
}

variable "logout_path" {
  description = "Path Cognito returns to after sign-out."
  type        = string
  default     = "/"
}

variable "domain_prefix" {
  description = "Prefix of the hosted login domain. A short hash of the account id is appended, because the prefix must be unique within the region."
  type        = string
  default     = "pc-dev-identity"
}
