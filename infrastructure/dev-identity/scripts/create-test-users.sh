#!/usr/bin/env bash
# Creates four synthetic test users in the development pool and puts three of them in a group:
#   dev-admin -> ADMIN, dev-owner -> OWNER_ADMIN, dev-vet -> VET_ADMIN, dev-nogroup -> no group.
#
# Passwords are generated here and written to a file OUTSIDE the repository, never to the terminal and never to
# Terraform state. Run it once after `terraform apply`:
#
#   scripts/create-test-users.sh <user-pool-id>
#
# The pool id is the `user_pool_id` Terraform output. Destroying the pool deletes the users with it.
set -euo pipefail

pool_id="${1:?usage: create-test-users.sh <user-pool-id>}"
region="${AWS_REGION:-us-east-1}"
credentials_dir="${PETCLINIC_DEV_CREDENTIALS_DIR:-$HOME/.petclinic-dev-identity}"
credentials_file="$credentials_dir/credentials.txt"

mkdir -p "$credentials_dir"
chmod 700 "$credentials_dir"
umask 077
: > "$credentials_file"

create_user() {
  local username="$1" group="$2"
  # 16 random hex characters plus fixed characters that satisfy the pool's password policy.
  local password
  password="$(openssl rand -hex 8)Aa1!x"

  aws cognito-idp admin-create-user --region "$region" --user-pool-id "$pool_id" \
    --username "$username" --message-action SUPPRESS > /dev/null
  aws cognito-idp admin-set-user-password --region "$region" --user-pool-id "$pool_id" \
    --username "$username" --password "$password" --permanent
  if [ -n "$group" ]; then
    aws cognito-idp admin-add-user-to-group --region "$region" --user-pool-id "$pool_id" \
      --username "$username" --group-name "$group"
  fi
  printf '%s %s %s\n' "$username" "${group:-none}" "$password" >> "$credentials_file"
}

create_user dev-admin ADMIN
create_user dev-owner OWNER_ADMIN
create_user dev-vet VET_ADMIN
create_user dev-nogroup ""

echo "Created 4 users in $pool_id. Usernames, groups and passwords are in $credentials_file"
