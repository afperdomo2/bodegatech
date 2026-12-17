#!/usr/bin/env bash
#
# Levanta el stack E2E y ejecuta Playwright.
#
# Requisitos: Docker, Java 25, Node 22/pnpm y los puertos 8080 (API) y 8081
# (management/Actuator) libres.
# La base E2E usa el puerto 5433 y vive en su propio proyecto de Compose, así
# que no toca la base de desarrollo (:5432).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE="docker compose -f $ROOT/compose.e2e.yml"
API_PORT="${API_PORT:-8080}"
MGMT_PORT="${MANAGEMENT_PORT:-8081}"
E2E_DB_PORT="${E2E_DB_PORT:-5433}"
LOG_FILE="${E2E_LOG:-$ROOT/build/e2e-backend.log}"

E2E_ADMIN_EMAIL="${E2E_ADMIN_EMAIL:-e2e-admin@bodegatech.local}"
E2E_ADMIN_PASSWORD="${E2E_ADMIN_PASSWORD:-E2eAdmin123!}"
E2E_OPERATOR_EMAIL="${E2E_OPERATOR_EMAIL:-e2e-operador@bodegatech.local}"
E2E_OPERATOR_PASSWORD="${E2E_OPERATOR_PASSWORD:-E2eOperador123!}"

BACKEND_PID=""
APP_PID=""

cleanup() {
  if [ -n "$APP_PID" ] && kill -0 "$APP_PID" 2>/dev/null; then
    kill "$APP_PID" 2>/dev/null || true
  fi
  if [ -n "$BACKEND_PID" ] && kill -0 "$BACKEND_PID" 2>/dev/null; then
    kill "$BACKEND_PID" 2>/dev/null || true
    wait "$BACKEND_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT
trap 'exit 130' INT TERM

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

command -v docker >/dev/null 2>&1 || fail "Docker no está instalado."
docker info >/dev/null 2>&1 || fail "Docker no está corriendo."
command -v pnpm >/dev/null 2>&1 || fail "pnpm no está instalado."

if curl -fsS -m 2 "http://localhost:$API_PORT/docs" >/dev/null 2>&1; then
  fail "El puerto $API_PORT ya está ocupado por otro backend. Detén \`./gradlew bootRun\` y vuelve a intentarlo."
fi

echo "==> PostgreSQL E2E en :$E2E_DB_PORT"
$COMPOSE up -d --wait

echo "==> Backend E2E en :$API_PORT (base bodegatech_e2e)"
mkdir -p "$(dirname "$LOG_FILE")"
(
  export DB_HOST=localhost
  export DB_PORT="$E2E_DB_PORT"
  export DB_NAME=bodegatech_e2e
  export DB_USER=bodegatech_e2e
  export DB_PASSWORD=bodegatech_e2e
  export SPRING_PROFILES_ACTIVE=dev
  # E2E arranca con el perfil dev, pero no debe reutilizar sesiones de desarrollo.
  export SESSION_PERSISTENT=false
  export APP_ADMIN_BOOTSTRAP_ENABLED=true
  export APP_ADMIN_EMAIL="$E2E_ADMIN_EMAIL"
  export APP_ADMIN_PASSWORD="$E2E_ADMIN_PASSWORD"
  export APP_AUTH_REGISTRATION_ENABLED=true
  # La suite E2E inicia sesión muchas veces desde la misma IP: límites holgados
  # para que el rate limiting no convierta un fallo de test en un 429.
  export RATE_LIMIT_LOGIN_PER_MINUTE=1000
  export RATE_LIMIT_REGISTER_PER_MINUTE=1000
  export APP_AUTH_MAX_FAILED_ATTEMPTS=1000
  export API_KEY="${API_KEY:-e2e-internal-api-key}"
  exec "$ROOT/gradlew" bootRun --no-daemon
) >"$LOG_FILE" 2>&1 &
BACKEND_PID=$!

echo "    log: $LOG_FILE"
for _ in $(seq 1 90); do
  if curl -fsS -m 2 "http://localhost:$MGMT_PORT/actuator/health/readiness" >/dev/null 2>&1; then
    break
  fi
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    tail -n 80 "$LOG_FILE" >&2 || true
    fail "El backend E2E terminó antes de estar listo."
  fi
  sleep 2
done

if ! curl -fsS -m 2 "http://localhost:$MGMT_PORT/actuator/health/readiness" >/dev/null 2>&1; then
  tail -n 80 "$LOG_FILE" >&2 || true
  fail "El backend E2E no respondió en 180 s."
fi

if command -v ss >/dev/null 2>&1; then
  APP_PID="$(ss -ltnpH "sport = :$API_PORT" 2>/dev/null | grep -oP 'pid=\K[0-9]+' | head -n 1 || true)"
fi

echo "==> Playwright"
cd "$ROOT/frontend"
E2E_API_URL="http://localhost:$API_PORT" \
  E2E_ADMIN_EMAIL="$E2E_ADMIN_EMAIL" \
  E2E_ADMIN_PASSWORD="$E2E_ADMIN_PASSWORD" \
  E2E_OPERATOR_EMAIL="$E2E_OPERATOR_EMAIL" \
  E2E_OPERATOR_PASSWORD="$E2E_OPERATOR_PASSWORD" \
  pnpm e2e "$@"
