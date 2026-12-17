#!/usr/bin/env bash
#
# Valida el contrato de configuración del proyecto.
#
# Uso:
#   ./scripts/check-env.sh                       # valida .env para el perfil dev
#   PROFILE=prod ./scripts/check-env.sh          # valida variables del entorno para prod
#   ./scripts/check-env.sh --template            # valida .env.example y docs/operations/configuration.md
#   ENV_FILE=ruta ./scripts/check-env.sh         # valida un fichero concreto
#
# No hace `source` del .env: lo parsea para evitar ejecutar contenido arbitrario.
# Las variables ya exportadas tienen prioridad sobre el fichero, igual que en Spring.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROFILE="${PROFILE:-dev}"
MODE="check"
ENV_FILE="${ENV_FILE:-}"
ENV_FILE_SET=0
[[ -n "$ENV_FILE" ]] && ENV_FILE_SET=1

usage() {
  sed -n '2,12p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

warn() { printf 'WARN: %s\n' "$*" >&2; }
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }
ok() { printf 'OK: %s\n' "$*"; }

while [[ $# -gt 0 ]]; do
  case "$1" in
    --template)
      MODE="template"
      shift
      ;;
    --profile)
      [[ $# -ge 2 ]] || fail "--profile requiere dev, staging o prod"
      PROFILE="$2"
      shift 2
      ;;
    --env-file)
      [[ $# -ge 2 ]] || fail "--env-file requiere una ruta"
      ENV_FILE="$2"
      ENV_FILE_SET=1
      shift 2
      ;;
    -h | --help)
      usage
      exit 0
      ;;
    *)
      fail "Opción desconocida: $1 (usa --help)"
      ;;
  esac
done

case "$PROFILE" in
  dev | staging | prod) ;;
  *) fail "PROFILE debe ser dev, staging o prod (recibido: $PROFILE)" ;;
esac

if [[ "$ENV_FILE_SET" -eq 0 ]]; then
  if [[ "$PROFILE" == "dev" ]]; then
    ENV_FILE="$ROOT/.env"
  else
    ENV_FILE=""
  fi
fi

# --- Variables conocidas -----------------------------------------------------
# Se construye desde los placeholders de application*.yml más las variables de
# plataforma que no viven en el YAML (Docker, frontend y propiedades estándar
# de Spring Boot).
YML_VARS=()
while IFS= read -r var; do
  YML_VARS+=("$var")
done < <(
  grep -rhoE '\$\{[A-Z_][A-Z0-9_]*' "$ROOT"/src/main/resources/application*.yml \
    | sed 's/^\${//' | sort -u
)

PLATFORM_VARS=(
  SPRING_PROFILES_ACTIVE
  JAVA_OPTS
  APP_VERSION
  TZ
  LOG_FILE
  API_URL
  REGISTRATION_ENABLED
  SERVER_SERVLET_SESSION_COOKIE_DOMAIN
  CONSOLE_LOG_THRESHOLD
  CONSOLE_LOG_CHARSET
  CONSOLE_LOG_STRUCTURED_FORMAT
)

declare -A KNOWN=()
for var in "${YML_VARS[@]}" "${PLATFORM_VARS[@]}"; do
  KNOWN["$var"]=1
done

REQUIRED_DEV=(DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD API_KEY)
REQUIRED_DEPLOY=(
  DB_URL
  DB_USER
  DB_PASSWORD
  API_KEY
  REMEMBER_ME_KEY
  CORS_ALLOWED_ORIGINS
  AWS_S3_BUCKET_NAME
  AWS_S3_PUBLIC_URL
)

INT_VARS=(
  DB_PORT
  SERVER_PORT
  MANAGEMENT_PORT
  CORS_MAX_AGE
  DB_POOL_SIZE
  DB_POOL_MIN_IDLE
  DB_POOL_TIMEOUT
  RATE_LIMIT_LOGIN_PER_MINUTE
  RATE_LIMIT_REGISTER_PER_MINUTE
  APP_AUTH_MAX_FAILED_ATTEMPTS
  APP_AUTH_LOCKOUT_MINUTES
  REMEMBER_ME_VALIDITY_DAYS
  AWS_S3_PRESIGNED_EXPIRATION
)

BOOL_VARS=(
  APP_AUTH_REGISTRATION_ENABLED
  APP_ADMIN_BOOTSTRAP_ENABLED
  CORS_ALLOW_CREDENTIALS
  RATE_LIMIT_ENABLED
  REMEMBER_ME_SECURE_COOKIE
  SESSION_COOKIE_SECURE
  SESSION_PERSISTENT
  REGISTRATION_ENABLED
)

# Carga el .env sin `source`: las variables ya exportadas no se sobrescriben.
load_env_file() {
  local file="$1" line key value
  [[ -f "$file" ]] || return 0

  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    [[ -z "$line" || "$line" =~ ^[[:space:]]*# ]] && continue

    if [[ ! "$line" =~ ^([A-Za-z_][A-Za-z0-9_]*)=(.*)$ ]]; then
      warn "Línea no válida en $file: $line"
      continue
    fi

    key="${BASH_REMATCH[1]}"
    value="${BASH_REMATCH[2]}"
    value="${value#"${value%%[![:space:]]*}"}"
    value="${value%"${value##*[![:space:]]}"}"

    if [[ -z "${!key+x}" ]]; then
      export "$key=$value"
    fi
  done < "$file"
}

is_blank() {
  local value="${1-}"
  [[ -z "${value//[[:space:]]/}" ]]
}

# --- Modo template -----------------------------------------------------------
check_template() {
  local template="$ROOT/.env.example"
  local catalog="$ROOT/docs/operations/configuration.md"
  local var
  local -a template_vars=()

  [[ -f "$template" ]] || fail "No existe $template"
  [[ -f "$catalog" ]] || fail "No existe $catalog"

  if grep -Eq '^[[:space:]]*#[[:space:]]*[A-Z_][A-Z0-9_]*=' "$template"; then
    fail "Hay variables comentadas en .env.example; el template debe estar activo"
  fi

  while IFS= read -r var; do
    template_vars+=("$var")
  done < <(grep -oE '^[A-Z_][A-Z0-9_]*=' "$template" | tr -d '=')

  for var in "${REQUIRED_DEV[@]}"; do
    grep -q "^${var}=" "$template" \
      || fail "Falta $var en .env.example (contrato local de dev)"
  done

  for var in "${template_vars[@]}"; do
    [[ -n "${KNOWN[$var]:-}" ]] \
      || fail "Variable desconocida en .env.example: $var"
    grep -Fq "$var" "$catalog" \
      || fail "Variable sin documentar en docs/operations/configuration.md: $var"
  done

  for var in "${YML_VARS[@]}"; do
    grep -Fq "$var" "$catalog" \
      || fail "Variable de application*.yml sin documentar en docs/operations/configuration.md: $var"
  done

  for var in "${PLATFORM_VARS[@]}"; do
    grep -Fq "$var" "$catalog" \
      || fail "Variable de plataforma sin documentar en docs/operations/configuration.md: $var"
  done

  ok "Template y catálogo coherentes con application*.yml"
}

# --- Modo valores ------------------------------------------------------------
check_values() {
  local var value

  if [[ "$PROFILE" == "dev" ]]; then
    [[ -n "$ENV_FILE" && -f "$ENV_FILE" ]] \
      || fail "No existe $ENV_FILE. Ejecuta: cp .env.example .env y completa API_KEY"
    load_env_file "$ENV_FILE"
  elif [[ -n "$ENV_FILE" ]]; then
    [[ -f "$ENV_FILE" ]] || fail "No existe $ENV_FILE"
    load_env_file "$ENV_FILE"
  fi

  if [[ "$PROFILE" == "dev" ]]; then
    for var in "${REQUIRED_DEV[@]}"; do
      is_blank "${!var-}" || continue
      if [[ "$var" == "API_KEY" ]]; then
        fail "API_KEY es obligatoria y no puede estar vacía. Añádela a .env"
      fi
      fail "$var es obligatoria en dev y está vacía"
    done
  else
    for var in "${REQUIRED_DEPLOY[@]}"; do
      is_blank "${!var-}" || continue
      fail "$var es obligatoria en $PROFILE y está vacía"
    done

    if [[ -z "${SPRING_PROFILES_ACTIVE-}" ]]; then
      warn "SPRING_PROFILES_ACTIVE no está definido; el artefacto no arrancará sin perfil"
    elif [[ "${SPRING_PROFILES_ACTIVE}" != "$PROFILE" ]]; then
      fail "SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE} no coincide con PROFILE=$PROFILE"
    fi

    case "${API_KEY-}" in
      dev-only-*)
        fail "API_KEY conserva un valor de desarrollo (dev-only-*); usa el secreto real de $PROFILE"
        ;;
    esac
    case "${REMEMBER_ME_KEY-}" in
      dev-only-*)
        fail "REMEMBER_ME_KEY conserva un valor de desarrollo (dev-only-*); usa el secreto real de $PROFILE"
        ;;
    esac
  fi

  for var in "${INT_VARS[@]}"; do
    value="${!var-}"
    [[ -z "$value" ]] && continue
    [[ "$value" =~ ^[0-9]+$ ]] || fail "$var debe ser un entero no negativo (valor: $value)"
  done

  for var in "${BOOL_VARS[@]}"; do
    value="${!var-}"
    [[ -z "$value" ]] && continue
    [[ "$value" == "true" || "$value" == "false" ]] \
      || fail "$var debe ser true o false (valor: $value)"
  done

  if [[ -n "${SESSION_TIMEOUT-}" ]] \
    && [[ ! "${SESSION_TIMEOUT}" =~ ^[0-9]+(ms|s|m|h|d)$ ]] \
    && [[ ! "${SESSION_TIMEOUT}" =~ ^P[0-9A-Z.]+$ ]]; then
    fail "SESSION_TIMEOUT debe usar un formato de Spring (p. ej. 8h, 30m, PT8H)"
  fi

  if [[ -n "$ENV_FILE" && -f "$ENV_FILE" ]]; then
    while IFS= read -r var; do
      [[ -n "${KNOWN[$var]:-}" ]] || warn "Variable no conocida en $ENV_FILE: $var"
    done < <(grep -oE '^[A-Z_][A-Z0-9_]*=' "$ENV_FILE" | tr -d '=')
  fi

  ok "Configuración válida para el perfil $PROFILE"
}

if [[ "$MODE" == "template" ]]; then
  check_template
else
  check_values
fi
