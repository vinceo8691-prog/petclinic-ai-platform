#!/usr/bin/env bash
# Creates four synthetic test users in the development pool and puts three of them in a group:
#   dev-admin -> ADMIN, dev-owner -> OWNER_ADMIN, dev-vet -> VET_ADMIN, dev-nogroup -> no group.
#
# Passwords are generated here and appended to a file OUTSIDE the repository, never printed and never put in Terraform
# state. Run it once after `terraform apply`:
#
#   scripts/create-test-users.sh <user-pool-id>
#
# The pool id is the `user_pool_id` Terraform output. Destroying the pool deletes the users with it.
#
# Safe to run again. A user that is already CONFIRMED is left alone, so its saved password is never lost. A user left
# half-made by an earlier failure gets a new password, appended as a new line (the last line for a user is the current
# one). The group is always (re)applied, which is harmless when it is already set.
set -euo pipefail

pool_id="${1:?usage: create-test-users.sh <user-pool-id>}"
region="${AWS_REGION:-us-east-1}"
credentials_dir="${PETCLINIC_DEV_CREDENTIALS_DIR:-$HOME/.petclinic-dev-identity}"
credentials_file="$credentials_dir/credentials.txt"

umask 077
mkdir -p "$credentials_dir"
chmod 700 "$credentials_dir"
touch "$credentials_file"

# Prints CONFIRMED, FORCE_CHANGE_PASSWORD and so on, or MISSING when the user does not exist. Any other error stops
# the script.
user_status() {
  local output
  if output="$(aws cognito-idp admin-get-user --region "$region" --user-pool-id "$pool_id" \
    --username "$1" --query UserStatus --output text 2>&1)"; then
    echo "$output"
  elif [[ "$output" == *UserNotFoundException* ]]; then
    echo "MISSING"
  else
    echo "$output" >&2
    return 1
  fi
}

create_user() {
  local username="$1" group="$2" status password
  status="$(user_status "$username")"

  if [ "$status" = "MISSING" ]; then
    aws cognito-idp admin-create-user --region "$region" --user-pool-id "$pool_id" \
      --username "$username" --message-action SUPPRESS > /dev/null
  fi

  if [ "$status" = "CONFIRMED" ]; then
    echo "$username already exists and is confirmed: password unchanged"
  else
    # 16 random hex characters plus fixed characters that satisfy the pool's password policy.
    password="$(openssl rand -hex 8)Aa1!x"
    aws cognito-idp admin-set-user-password --region "$region" --user-pool-id "$pool_id" \
      --username "$username" --password "$password" --permanent
    # Written straight away, before the group step, so a later failure cannot lose it.
    printf '%s %s %s\n' "$username" "${group:-none}" "$password" >> "$credentials_file"
  fi

  if [ -n "$group" ]; then
    aws cognito-idp admin-add-user-to-group --region "$region" --user-pool-id "$pool_id" \
      --username "$username" --group-name "$group"
  fi
}

create_user dev-admin ADMIN
create_user dev-owner OWNER_ADMIN
create_user dev-vet VET_ADMIN
create_user dev-nogroup ""

echo "Done. Usernames, groups and passwords are in $credentials_file"
