#!/usr/bin/env bash
# Genera el config.json de runtime de la SPA desde variables de entorno.
#
# Uso:
#   API_URL=https://api.example.com/api REGISTRATION_ENABLED=false \
#     ./scripts/frontend-config.sh
#
# El destino por defecto es la salida de `pnpm build` (Angular application builder).

set -euo pipefail

DIST_DIR="${1:-frontend/dist/bodegatech-ui/browser}"
API_URL="${API_URL:?API_URL es obligatoria}"
REGISTRATION_ENABLED="${REGISTRATION_ENABLED:-false}"

case "${REGISTRATION_ENABLED}" in
  true | false) ;;
  *)
    echo "REGISTRATION_ENABLED debe ser true o false" >&2
    exit 1
    ;;
esac

if [[ "${API_URL}" == *'"'* || "${API_URL}" == *'\'* ]]; then
  echo "API_URL no puede contener comillas ni barras invertidas" >&2
  exit 1
fi

if [[ ! -d "${DIST_DIR}" ]]; then
  echo "No existe ${DIST_DIR}: ejecuta 'cd frontend && pnpm build' antes" >&2
  exit 1
fi

cat >"${DIST_DIR}/config.json" <<JSON
{
  "apiUrl": "${API_URL}",
  "registrationEnabled": ${REGISTRATION_ENABLED}
}
JSON

echo "config.json escrito en ${DIST_DIR}"
