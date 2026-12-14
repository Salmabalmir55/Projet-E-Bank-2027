#!/usr/bin/env bash
# Importe le realm "ebank" dans Keycloak via l'API d'administration (idempotent).
# Usage: ./infra/keycloak/import-realm.sh [http://localhost:8180]
set -euo pipefail
KC="${1:-http://localhost:8180}"
DIR="$(cd "$(dirname "$0")" && pwd)"

TOKEN=$(curl -s -X POST "$KC/realms/master/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=admin-cli -d username=admin -d password=admin \
  | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')

if [ "$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" "$KC/admin/realms/ebank")" = "200" ]; then
  echo "Le realm 'ebank' existe deja: rien a faire."
else
  curl -sf -X POST "$KC/admin/realms" -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" --data-binary @"$DIR/ebank-realm.json"
  echo "Realm 'ebank' importe (client1/client123, client2/client123, conseiller1/conseiller123)."
fi
