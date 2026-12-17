#!/bin/sh
# Genera config.json desde el entorno al arrancar el contenedor.
#
# Mantiene el mismo artefacto para staging y producción (ADR-0016). Falla si
# falta API_URL: es mejor no arrancar que servir una SPA apuntando a localhost.
set -eu

: "${API_URL:?API_URL es obligatoria (p. ej. https://api.staging.example.com/api)}"
REGISTRATION_ENABLED="${REGISTRATION_ENABLED:-false}"

case "${REGISTRATION_ENABLED}" in
  true | false) ;;
  *)
    echo "REGISTRATION_ENABLED debe ser true o false" >&2
    exit 1
    ;;
esac

case "${API_URL}" in
  *\"* | *\\*)
    echo "API_URL no puede contener comillas ni barras invertidas" >&2
    exit 1
    ;;
esac

printf '{\n  "apiUrl": "%s",\n  "registrationEnabled": %s\n}\n' \
  "${API_URL}" "${REGISTRATION_ENABLED}" >/usr/share/nginx/html/config.json

echo "config.json escrito para ${API_URL}"
