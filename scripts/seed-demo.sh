#!/usr/bin/env bash
# Loads the DEMO-labelled dataset into one account. The demo endpoint requires a session, so the
# script signs in first with TOKENSCOPE_USERNAME and TOKENSCOPE_PASSWORD (account created in the
# interface or with POST /api/v1/auth/register).
set -euo pipefail

port="${BACKEND_PORT:-8080}"
base="http://localhost:${port}/api/v1"
username="${TOKENSCOPE_USERNAME:?Set TOKENSCOPE_USERNAME to the account that receives the demo data}"
password="${TOKENSCOPE_PASSWORD:?Set TOKENSCOPE_PASSWORD to the password of that account}"

# The session cookie only lives in this temporary file, removed on exit.
cookies="$(mktemp)"
trap 'rm -f "$cookies"' EXIT

# Escapes the two characters that would break a JSON string: backslash and double quote.
json_string() {
  local value="${1//\\/\\\\}"
  printf '"%s"' "${value//\"/\\\"}"
}
credentials="{\"username\":$(json_string "$username"),\"password\":$(json_string "$password")}"

if ! curl -fsS -c "$cookies" -H 'Content-Type: application/json' -d "$credentials" \
  "$base/auth/login" > /dev/null; then
  printf 'Connexion impossible pour « %s ». Vérifiez le compte et que le backend répond sur http://localhost:%s.\n' \
    "$username" "$port" >&2
  exit 1
fi

if ! result="$(curl -fsS -b "$cookies" -X POST "$base/demo/load")"; then
  printf 'Impossible de charger la démonstration sur http://localhost:%s.\n' "$port" >&2
  exit 1
fi

printf '%s\n' "$result"
