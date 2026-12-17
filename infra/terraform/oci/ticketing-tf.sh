#!/usr/bin/env bash

set +x
set -euo pipefail
umask 077

fail() {
  printf 'ERROR: %s\n' "$1" >&2
  exit 1
}

usage() {
  cat <<'HELP'
Ticketing OCI Terraform operator

Usage:
  ./ticketing-tf.sh validate
  ./ticketing-tf.sh test
  ./ticketing-tf.sh plan
  ./ticketing-tf.sh plan --public-ipv4

Public IPv4 requires prior cost eligibility verification.
Cloudflare and dedicated storage remain disabled.
Apply and destroy are not authorized by this script.
HELP
}

MODE="${1:-}"
PUBLIC_IPV4=false

case "$MODE" in
  validate|test)
    if [[ $# -ne 1 ]]; then
      usage
      exit 2
    fi
    ;;
  plan)
    if [[ $# -eq 2 && "${2:-}" == "--public-ipv4" ]]; then
      PUBLIC_IPV4=true
    elif [[ $# -ne 1 ]]; then
      usage
      exit 2
    fi
    ;;
  *)
    usage
    exit 2
    ;;
esac

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

TF=/usr/bin/terraform

[[ -x "$TF" ]] || fail "Terraform executable not found."

# Prevent inherited Terraform arguments and inputs.
while IFS= read -r name; do
  case "$name" in
    TF_VAR_*|TF_CLI_ARGS*|TF_LOG*)
      unset "$name"
      ;;
  esac
done < <(compgen -e)

unset TF_DATA_DIR TF_WORKSPACE TF_REATTACH_PROVIDERS
unset OCI_PRIVATE_KEY OCI_PRIVATE_KEY_PATH
unset OCI_PRIVATE_KEY_PASSWORD OCI_CONFIG_FILE_PROFILE
unset OCI_CLI_PASSPHRASE OCI_GO_SDK_DEBUG

export TF_IN_AUTOMATION=1
export TF_INPUT=0

# Refuse automatically loaded variable files.
shopt -s nullglob

for file in terraform.tfvars terraform.tfvars.json \
            *.auto.tfvars *.auto.tfvars.json; do
  if [[ -e "$file" || -L "$file" ]]; then
    fail "Unexpected automatic variable file: $file"
  fi
done

case "$MODE" in
  validate)
    "$TF" fmt -check -recursive
    "$TF" validate -no-color
    exit 0
    ;;
  test)
    "$TF" test -no-color
    exit 0
    ;;
esac

CONFIG="$HOME/.oci/config"
API_KEY="$HOME/.oci/ticketing_api_key.pem"
SSH_KEY="$HOME/.ssh/ticketing_oci_ed25519.pub"

[[ -f "$CONFIG" ]] || fail "OCI configuration not found."
[[ -f "$API_KEY" ]] || fail "OCI API key not found."
[[ -f "$SSH_KEY" ]] || fail "SSH public key not found."

[[ "$(stat -c '%a' "$CONFIG")" == "600" ]] ||
  fail "OCI configuration permissions must be 600."

[[ "$(stat -c '%a' "$API_KEY")" == "600" ]] ||
  fail "OCI API key permissions must be 600."

ssh-keygen -lf "$SSH_KEY" >/dev/null ||
  fail "Invalid SSH public key."

PROFILE_VALUES=$(python3 - <<'PY'
import configparser
from pathlib import Path

config = configparser.RawConfigParser()
config.read(Path.home() / ".oci/config")

profile = config["TICKETING"]

if profile["region"] != "sa-bogota-1":
    raise SystemExit("ERROR: Unexpected OCI region.")

expected_key = Path.home() / ".oci/ticketing_api_key.pem"
profile_key = Path(profile["key_file"]).expanduser()

if profile_key.resolve() != expected_key.resolve():
    raise SystemExit("ERROR: Unexpected OCI API key path.")

for field in ("tenancy", "user", "fingerprint"):
    value = profile[field].strip()

    if not value or "\n" in value or "\r" in value:
        raise SystemExit(f"ERROR: Invalid profile field: {field}")

    print(value)
PY
)

mapfile -t PROFILE <<< "$PROFILE_VALUES"

[[ "${#PROFILE[@]}" -eq 3 ]] ||
  fail "Incomplete OCI profile."

export TF_VAR_tenancy_ocid="${PROFILE[0]}"
export TF_VAR_oci_user_ocid="${PROFILE[1]}"
export TF_VAR_oci_fingerprint="${PROFILE[2]}"
export TF_VAR_ssh_public_key="$(cat "$SSH_KEY")"

read -rp "Current operator public IPv4 CIDR (/32): " \
  TF_VAR_operator_ssh_cidr </dev/tty

python3 - "$TF_VAR_operator_ssh_cidr" <<'PY'
import ipaddress
import sys

try:
    network = ipaddress.IPv4Network(sys.argv[1], strict=True)

    if network.prefixlen != 32:
        raise ValueError("A /32 prefix is required.")

    if not network.network_address.is_global:
        raise ValueError("A globally routable IPv4 is required.")

except ValueError as exc:
    raise SystemExit(f"ERROR: {exc}")
PY

export TF_VAR_operator_ssh_cidr

trap 'unset TF_VAR_oci_api_key_passphrase' EXIT

read -rsp "OCI API key passphrase: " \
  TF_VAR_oci_api_key_passphrase </dev/tty
echo

[[ -n "$TF_VAR_oci_api_key_passphrase" ]] ||
  fail "An API key passphrase is required."

export TF_VAR_oci_api_key_passphrase

echo "========== TICKETING OCI PLAN =========="
echo "Public IPv4: $PUBLIC_IPV4"
echo "Dedicated data volume: false"
echo "Cloudflare Tunnel: false"
echo "Apply authorization: NOT GRANTED"

"$TF" plan \
  -input=false \
  -no-color \
  -var="enable_public_ipv4=$PUBLIC_IPV4" \
  -var="enable_data_volume=false" \
  -var="enable_cloudflare_tunnel=false"

echo "Plan completed. No infrastructure applied."
