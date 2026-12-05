#!/usr/bin/env bash
set -euo pipefail

port="${BACKEND_PORT:-8080}"
url="http://localhost:${port}/api/v1/demo/load"

if ! result="$(curl -fsS -X POST "$url")"; then
  printf 'Impossible de charger la démonstration. Vérifiez que le backend répond sur http://localhost:%s.\n' "$port" >&2
  exit 1
fi

printf '%s\n' "$result"
