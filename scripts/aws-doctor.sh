#!/usr/bin/env bash
#
# aws-doctor — diagnóstico de solo lectura del stack de imágenes en AWS.
#
# ⚠️ ÁMBITO: SOLO DESARROLLO LOCAL (terraform/environments/dev)
#   - No es una herramienta de producción: está pensada para el entorno dev, donde el
#     backend vive en localhost detrás de un túnel de Cloudflare.
#   - Aborta si el recurso resuelto no lleva "-dev-" en el nombre, para que nunca
#     consulte (ni confunda) los recursos de prod, que viven en la misma cuenta AWS.
#   - 100 % de lectura: describe/lee Lambda, SQS, CloudWatch, SNS y S3. No escribe,
#     no aplica Terraform y no borra nada.
#   - No imprime secretos: compara la API_KEY del backend con la de la Lambda, pero
#     nunca muestra su valor.
#
# QUÉ COMPRUEBA
#   1. Credenciales AWS y outputs de Terraform disponibles
#   2. Lambda: estado, última modificación y si API_URL coincide con terraform.tfvars
#   3. API_KEY del .env vs API_KEY de la Lambda
#   4. Trigger SQS -> Lambda habilitado
#   5. Profundidad de la cola principal y de la DLQ
#   6. Alarmas: estado y si tienen destinatario (SNS)
#   7. Suscripciones SNS pendientes de confirmar
#   8. Backend alcanzable a través del túnel (health/readiness)
#   9. Logs recientes: errores y timeouts, distinguiendo los anteriores al último deploy
#
# REQUISITOS
#   - AWS CLI v2 autenticado (aws sts get-caller-identity debe responder)
#   - Terraform >= 1.11 con `make tf-init` ejecutado (lee outputs de dev)
#   - jq y curl
#
# USO
#   make aws-doctor
#   SINCE=2h ./scripts/aws-doctor.sh        # ventana de logs (por defecto 1h)
#   AWS_REGION=us-east-2 ./scripts/aws-doctor.sh
#
# SALIDA
#   ✅ correcto · ⚠️ aviso (funciona, pero conviene mirar) · ❌ fallo
#   Exit code 1 si hay al menos un ❌ (útil para encadenarlo en un script).
#
# RENDIMIENTO
#   Las consultas independientes (colas, alarmas, SNS, logs, túnel) se lanzan en
#   paralelo. Sin eso el script tarda ~27 s solo en esperar a AWS.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TF_DEV="$ROOT/terraform/environments/dev"
TFVARS="$TF_DEV/terraform.tfvars"
DOTENV="$ROOT/.env"
SINCE="${SINCE:-1h}"

FAIL=0
WARN=0

# --- Salida -----------------------------------------------------------------

section() { printf '\n\033[1m%s\033[0m\n' "$*"; }
ok()      { printf '  ✅ %s\n' "$*"; }
warn()    { printf '  ⚠️  %s\n' "$*"; WARN=$((WARN + 1)); }
fail()    { printf '  ❌ %s\n' "$*"; FAIL=$((FAIL + 1)); }
info()    { printf '     %s\n' "$*"; }

# --- Utilidades -------------------------------------------------------------

# Convierte 30m / 2h / 1d a minutos. Valor por defecto: 60.
since_minutes() {
  local raw="${1:-60m}" n unit
  n="${raw%[smhd]}"
  unit="${raw#"$n"}"
  case "$n" in
    '' | *[!0-9]*) echo 60; return ;;
  esac
  case "$unit" in
    m | "") echo "${n:-60}" ;;
    h) echo $((n * 60)) ;;
    d) echo $((n * 24 * 60)) ;;
    *) echo 60 ;;
  esac
}

# Lee una variable string de terraform.tfvars sin ejecutar Terraform.
tfvar() {
  [ -f "$TFVARS" ] || return 1
  sed -nE "s/^[[:space:]]*$1[[:space:]]*=[[:space:]]*\"([^\"]+)\".*/\\1/p" "$TFVARS" | head -1
}

# Compara dos URLs ignorando la barra final.
same_url() {
  local a="${1%/}" b="${2%/}"
  [ -n "$a" ] && [ "$a" = "$b" ]
}

# Cierto si el valor numérico (posible "22.0" o "None") es mayor que cero.
nonzero() {
  awk -v v="$1" 'BEGIN { exit !(v + 0 > 0) }'
}

REGION="${AWS_REGION:-$(tfvar region || true)}"
REGION="${REGION:-us-east-2}"
MINUTES="$(since_minutes "$SINCE")"
START_MS=$((( $(date +%s) - MINUTES * 60 ) * 1000))

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

printf '\033[1maws-doctor\033[0m — diagnóstico de dev (%s, últimos %s min)\n' "$REGION" "$MINUTES"

# --- 1. Prerrequisitos ------------------------------------------------------

section "Prerrequisitos"

MISSING=""
for bin in aws terraform jq curl; do
  command -v "$bin" >/dev/null 2>&1 || MISSING="$MISSING $bin"
done
if [ -n "$MISSING" ]; then
  fail "Faltan dependencias:$MISSING"
  info "Instálalas: awscli v2, terraform >= 1.11, jq, curl"
  exit 1
fi
ok "AWS CLI $(aws --version 2>/dev/null | cut -d' ' -f1 | cut -d/ -f2)"

# Una sola llamada a STS: sirve de comprobación y de dato.
if ! IDENTITY="$(aws sts get-caller-identity --region "$REGION" --output json 2>/dev/null)"; then
  fail "Sin credenciales AWS válidas (token vencido o perfil mal configurado)"
  info "Renueva la sesión: aws sso login --profile <perfil>  ·  o revisa AWS_PROFILE"
  exit 1
fi
ok "Credenciales AWS válidas (cuenta $(jq -r '.Account' <<<"$IDENTITY"))"

if [ ! -d "$TF_DEV/.terraform" ]; then
  fail "Terraform de dev sin inicializar"
  info "Ejecuta: make tf-init"
  exit 1
fi

# --- 2. Recursos de dev -----------------------------------------------------

section "Recursos de dev"

# Un único `terraform output -json`: cada llamada relee el state remoto (~2 s).
OUT_JSON="$(terraform -chdir="$TF_DEV" output -json 2>/dev/null || echo '{}')"
FN="$(jq -r '.lambda_function_name.value // empty' <<<"$OUT_JSON")"
QUEUE_URL="$(jq -r '.sqs_queue_url.value // empty' <<<"$OUT_JSON")"
DLQ_URL="$(jq -r '.sqs_dlq_url.value // empty' <<<"$OUT_JSON")"
TOPIC_ARN="$(jq -r '.alarm_topic_arn.value // empty' <<<"$OUT_JSON")"

if [ -z "$FN" ]; then
  fail "No se pudo leer el output 'lambda_function_name' de dev"
  info "Revisa 'make tf-init' y el state remoto"
  exit 1
fi

# Candado: nunca operar sobre recursos que no sean de dev.
case "$FN" in
  *-dev-*) ok "Recurso de dev: $FN" ;;
  *)
    fail "'$FN' no parece un recurso dev (falta '-dev-'). Abortando."
    exit 1
    ;;
esac

LOG_GROUP="/aws/lambda/$FN"
ALARM_PREFIX="$(printf '%s' "$FN" | cut -d- -f1-2)"
START_ISO="$(date -u -d "@$((START_MS / 1000))" +%Y-%m-%dT%H:%M:%SZ)"
END_ISO="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

# Momento del último deploy de la Lambda: separa los errores históricos de los actuales.
DEPLOY_EPOCH=""
DEPLOY_MS=""
DEPLOY_ISO=""
DEPLOY_LABEL=""
DEPLOY_IN_WINDOW=0

# --- 3. Lambda --------------------------------------------------------------

section "Lambda"

# Una sola llamada para estado, fecha, URL y clave.
CFG_JSON="$(aws lambda get-function-configuration --function-name "$FN" --region "$REGION" \
  --output json 2>/dev/null || echo '{}')"
LAMBDA_STATE="$(jq -r '.State // ""' <<<"$CFG_JSON")"
LAST_MOD="$(jq -r '.LastModified // ""' <<<"$CFG_JSON")"
LAMBDA_URL="$(jq -r '.Environment.Variables.API_URL // ""' <<<"$CFG_JSON")"
LAMBDA_KEY="$(jq -r '.Environment.Variables.API_KEY // ""' <<<"$CFG_JSON")"

if [ "$LAMBDA_STATE" = "Active" ]; then
  ok "Estado: Active"
else
  fail "Estado: ${LAMBDA_STATE:-desconocido} (debería ser Active)"
fi

if [ -n "$LAST_MOD" ]; then
  DEPLOY_EPOCH="$(date -u -d "$LAST_MOD" +%s 2>/dev/null || true)"
  if [ -n "$DEPLOY_EPOCH" ]; then
    DEPLOY_MS=$((DEPLOY_EPOCH * 1000))
    DEPLOY_ISO="$(date -u -d "@$DEPLOY_EPOCH" +%Y-%m-%dT%H:%M:%SZ)"
    DEPLOY_LABEL="$(date -u -d "@$DEPLOY_EPOCH" +'%H:%M UTC')"
    # Solo tiene sentido separar si el deploy cayó dentro de la ventana analizada.
    if [ "$DEPLOY_MS" -gt "$START_MS" ]; then
      DEPLOY_IN_WINDOW=1
    fi
  fi
fi
info "Última modificación: ${LAST_MOD:-?}"

TF_URL="$(tfvar backend_api_url || true)"
if [ -z "$TF_URL" ]; then
  warn "No hay backend_api_url en terraform.tfvars"
elif same_url "$LAMBDA_URL" "$TF_URL"; then
  ok "API_URL coincide con terraform.tfvars"
else
  fail "API_URL desalineada"
  info "Lambda:   ${LAMBDA_URL:-?}"
  info "tfvars:   $TF_URL"
  info "Corrige backend_api_url y aplica: make tf-plan && make tf-apply"
fi

if [ ! -f "$DOTENV" ]; then
  warn "No existe .env en la raíz (copia .env.example y completa API_KEY)"
else
  ENV_KEY="$(sed -nE 's/^API_KEY=(.*)$/\1/p' "$DOTENV" | head -1)"
  if [ -z "$ENV_KEY" ]; then
    warn "API_KEY vacía en .env"
  elif [ -z "$LAMBDA_KEY" ]; then
    fail "La Lambda no tiene API_KEY configurada"
  elif [ "$ENV_KEY" = "$LAMBDA_KEY" ]; then
    ok "API_KEY del .env coincide con la Lambda"
  else
    fail "API_KEY desalineada: el callback responderá 403 y acabará en la DLQ"
    info "Alinea .env (API_KEY) y terraform.tfvars (internal_api_key), luego aplica"
  fi
fi

# --- 4. Trigger SQS ---------------------------------------------------------

section "Trigger SQS → Lambda"

MAPPING="$(aws lambda list-event-source-mappings --function-name "$FN" --region "$REGION" \
  --query 'EventSourceMappings[0].State' --output text 2>/dev/null || true)"

case "$MAPPING" in
  Enabled) ok "Event source mapping: Enabled" ;;
  "" | None) fail "La Lambda no tiene event source mapping (no la dispara ninguna cola)" ;;
  *) fail "Event source mapping: $MAPPING (debería ser Enabled)" ;;
esac

# --- 5-8. Consultas en paralelo ---------------------------------------------

# Cada consulta escribe su resultado en un archivo; los fallos se tratan al imprimir.
(
  aws sqs get-queue-attributes --queue-url "$QUEUE_URL" --region "$REGION" \
    --attribute-names ApproximateNumberOfMessages ApproximateNumberOfMessagesNotVisible \
    --query 'Attributes' --output json >"$TMP/main.json" 2>/dev/null
) &
(
  aws sqs get-queue-attributes --queue-url "$DLQ_URL" --region "$REGION" \
    --attribute-names ApproximateNumberOfMessages \
    --query 'Attributes' --output json >"$TMP/dlq.json" 2>/dev/null
) &
(
  aws cloudwatch describe-alarms --alarm-name-prefix "$ALARM_PREFIX" --region "$REGION" \
    --query 'MetricAlarms[].[AlarmName,StateValue,length(AlarmActions)]' --output text \
    >"$TMP/alarms.txt" 2>/dev/null
) &
if [ -n "$TOPIC_ARN" ]; then
  (
    aws sns list-subscriptions-by-topic --topic-arn "$TOPIC_ARN" --region "$REGION" \
      --query 'Subscriptions[].SubscriptionArn' --output text >"$TMP/subs.txt" 2>/dev/null
  ) &
fi
(
  # filter-log-events pagina y evalúa --query por página: se suman los conteos.
  aws logs filter-log-events --log-group-name "$LOG_GROUP" --region "$REGION" \
    --start-time "$START_MS" --filter-pattern '"ERROR"' \
    --query 'length(events)' --output text 2>/dev/null | awk '{s += $1} END {print s + 0}' \
    >"$TMP/errors.txt"
) &
# Errores posteriores al último deploy: los de antes no cuentan como fallo actual.
if [ "$DEPLOY_IN_WINDOW" = "1" ]; then
  (
    aws logs filter-log-events --log-group-name "$LOG_GROUP" --region "$REGION" \
      --start-time "$DEPLOY_MS" --filter-pattern '"ERROR"' \
      --query 'length(events)' --output text 2>/dev/null | awk '{s += $1} END {print s + 0}' \
      >"$TMP/errors_after.txt"
  ) &
  (
    aws cloudwatch get-metric-statistics --namespace AWS/Lambda --metric-name Errors \
      --dimensions Name=FunctionName,Value="$FN" \
      --start-time "$DEPLOY_ISO" --end-time "$END_ISO" --period 300 --statistics Sum \
      --query 'sum(Datapoints[].Sum)' --output text 2>/dev/null \
      >"$TMP/lambda_errors_after.txt"
  ) &
fi
(
  aws logs filter-log-events --log-group-name "$LOG_GROUP" --region "$REGION" \
    --start-time "$START_MS" --query 'events[].message' --output text 2>/dev/null \
    >"$TMP/all.log"
) &
(
  aws cloudwatch get-metric-statistics --namespace AWS/Lambda --metric-name Errors \
    --dimensions Name=FunctionName,Value="$FN" \
    --start-time "$START_ISO" --end-time "$END_ISO" --period 300 --statistics Sum \
    --query 'sum(Datapoints[].Sum)' --output text 2>/dev/null >"$TMP/lambda_errors.txt"
) &
if [ -n "$LAMBDA_URL" ]; then
  (
    # El túnel solo expone :8080 (API); Actuator vive en :8081 y no es público.
    # /docs basta para comprobar que el backend es alcanzable desde la Lambda.
    curl -sS -m 6 -o /dev/null -w '%{http_code}' \
      "${LAMBDA_URL%/}/docs" >"$TMP/http.txt" 2>/dev/null ||
      echo "000" >"$TMP/http.txt"
  ) &
fi

wait 2>/dev/null || true

# --- 5. Colas ---------------------------------------------------------------

section "Colas SQS"

# jq sobre un archivo vacío sale 0 sin imprimir nada, así que `read` recibe EOF y
# devuelve 1: sin `|| true` y los defaults, `set -e` mataría el script aquí.
read -r MAIN_DEPTH MAIN_INFLIGHT < <(jq -r \
  '"\(.ApproximateNumberOfMessages // "?") \(.ApproximateNumberOfMessagesNotVisible // "?")"' \
  "$TMP/main.json" 2>/dev/null || echo "? ?") || true
MAIN_DEPTH="${MAIN_DEPTH:-?}"
MAIN_INFLIGHT="${MAIN_INFLIGHT:-?}"
DLQ_DEPTH="$(jq -r '.ApproximateNumberOfMessages // "?"' "$TMP/dlq.json" 2>/dev/null || echo "?")"
DLQ_DEPTH="${DLQ_DEPTH:-?}"

info "Cola principal: ${MAIN_DEPTH} visibles · ${MAIN_INFLIGHT} en vuelo"
if [ "$DLQ_DEPTH" = "?" ] || [ -z "$DLQ_DEPTH" ]; then
  warn "No se pudo leer la DLQ"
elif [ "$DLQ_DEPTH" = "0" ]; then
  ok "DLQ vacía"
else
  fail "DLQ con $DLQ_DEPTH mensaje(s): hay imágenes que no se procesaron"
  info "Léelos: aws sqs receive-message --queue-url \"$DLQ_URL\" --visibility-timeout 0"
  info "Recupéralos: aws sqs start-message-move-task --source-arn <arn-de-la-dlq>"
fi

# --- 6. Alarmas y SNS -------------------------------------------------------

section "Alarmas y notificaciones"

if [ -z "$TOPIC_ARN" ]; then
  warn "Sin topic SNS: las alarmas existen pero no avisan a nadie"
  info "Añade emails en alarm_emails (terraform.tfvars) y aplica"
else
  ok "Topic SNS configurado"
  if [ -f "$TMP/subs.txt" ]; then
    PENDING="$(grep -c 'PendingConfirmation' "$TMP/subs.txt" 2>/dev/null || true)"
    if [ "${PENDING:-0}" = "0" ]; then
      ok "Todas las suscripciones confirmadas"
    else
      warn "$PENDING suscripción(es) sin confirmar: falta pulsar el enlace del correo"
    fi
  fi
fi

if [ ! -s "$TMP/alarms.txt" ]; then
  warn "No se encontraron alarmas con prefijo $ALARM_PREFIX"
else
  while IFS=$'\t' read -r A_NAME A_STATE A_ACTIONS; do
    [ -n "$A_NAME" ] || continue
    if [ "$A_STATE" = "ALARM" ]; then
      fail "$A_NAME: ALARM"
    else
      ok "$A_NAME: $A_STATE"
    fi
    if [ "${A_ACTIONS:-0}" = "0" ]; then
      warn "$A_NAME sin acciones: no notifica aunque se dispare"
    fi
  done <"$TMP/alarms.txt"
fi

# --- 7. Backend / túnel -----------------------------------------------------

section "Backend alcanzable (túnel)"

if [ -z "$LAMBDA_URL" ]; then
  warn "Sin API_URL: no se puede comprobar el callback"
else
  CODE="$(tr -d '[:space:]' <"$TMP/http.txt" 2>/dev/null || echo "000")"
  case "${CODE:-000}" in
    200) ok "el backend responde 200 a través del túnel" ;;
    000) fail "Sin respuesta en 6 s: el túnel está caído y la Lambda agotará el timeout"
      info "Levántalo con: make tunnel  ·  y actualiza backend_api_url + apply" ;;
    502 | 530) fail "El túnel responde $CODE: no llega al backend local"
      info "¿Está corriendo 'make backend' en :8080?" ;;
    *) fail "el backend responde $CODE vía túnel (se esperaba 200)" ;;
  esac
fi

# --- 8. Logs ----------------------------------------------------------------

section "Logs recientes (últimos $MINUTES min)"

ERRORS="$(tr -d '[:space:]' <"$TMP/errors.txt" 2>/dev/null || echo "?")"
INVOCATION_ERRORS="$(tr -d '[:space:]' <"$TMP/lambda_errors.txt" 2>/dev/null || true)"
# La métrica llega como "3.0": printf de bash no acepta decimales para %.0f, así que
# se normaliza con awk. Archivo vacío = la consulta falló.
if [ -n "$INVOCATION_ERRORS" ]; then
  INVOCATION_ERRORS="$(printf '%s' "$INVOCATION_ERRORS" | awk '{printf "%.0f", $1 + 0}')"
else
  INVOCATION_ERRORS="?"
fi

ERRORS_AFTER="0"
INVOCATION_AFTER="0"
if [ "$DEPLOY_IN_WINDOW" = "1" ]; then
  ERRORS_AFTER="$(tr -d '[:space:]' <"$TMP/errors_after.txt" 2>/dev/null || true)"
  INVOCATION_AFTER="$(tr -d '[:space:]' <"$TMP/lambda_errors_after.txt" 2>/dev/null || true)"
  INVOCATION_AFTER="$(printf '%s' "$INVOCATION_AFTER" | awk '{printf "%.0f", $1 + 0}')"
  [ -n "$ERRORS_AFTER" ] || ERRORS_AFTER="0"
fi

# Con un deploy reciente, lo que importa es lo ocurrido DESPUÉS; lo anterior es historia.
if [ "$DEPLOY_IN_WINDOW" = "1" ]; then
  if [ "$ERRORS_AFTER" = "0" ] && ! nonzero "$INVOCATION_AFTER"; then
    ok "Sin errores desde el deploy de $DEPLOY_LABEL"
    if [ "${ERRORS:-0}" != "0" ] || nonzero "$INVOCATION_ERRORS"; then
      info "$ERRORS línea(s) ERROR y $INVOCATION_ERRORS invocación(es) fallida(s) anteriores al deploy"
    fi
  else
    if [ "$ERRORS_AFTER" != "0" ]; then
      fail "$ERRORS_AFTER línea(s) con ERROR desde el deploy de $DEPLOY_LABEL"
    fi
    if nonzero "$INVOCATION_AFTER"; then
      fail "$INVOCATION_AFTER invocación(es) fallida(s) desde el deploy de $DEPLOY_LABEL"
    fi
    info "Antes del deploy: $ERRORS línea(s) ERROR y $INVOCATION_ERRORS invocación(es) fallida(s)"
  fi
elif [ "${ERRORS:-0}" = "0" ] && ! nonzero "$INVOCATION_ERRORS"; then
  ok "Sin errores en la ventana"
else
  if [ "${ERRORS:-0}" != "0" ]; then
    warn "$ERRORS línea(s) con ERROR en el log"
  fi
  if nonzero "$INVOCATION_ERRORS"; then
    fail "$INVOCATION_ERRORS invocación(es) fallida(s) según AWS/Lambda (incluye timeouts)"
  fi
fi

info "Últimas líneas:"
# Un mensaje multilínea (p. ej. una página HTML de Cloudflare) se parte en varios
# registros; se prefieren las líneas que parecen registros de la Lambda.
LAST="$(grep -E '^(START|END|REPORT) RequestId|[[:space:]](INFO|WARN|ERROR|DEBUG)[[:space:]]' \
  "$TMP/all.log" 2>/dev/null | tail -n 5 || true)"
[ -n "$LAST" ] || LAST="$(tail -n 5 "$TMP/all.log" 2>/dev/null || true)"

if [ -z "$LAST" ] || [ "$LAST" = "None" ]; then
  info "(sin eventos de la Lambda en la ventana)"
else
  printf '%s\n' "$LAST" | sed 's/^/       /'
fi

# --- Resumen ----------------------------------------------------------------

printf '\n\033[1mResumen\033[0m: %d fallo(s), %d aviso(s)\n' "$FAIL" "$WARN"

if [ "$FAIL" -gt 0 ]; then
  info "Sigue el RUNBOOK §3.5 (la imagen no llega a READY) para el siguiente paso."
  exit 1
fi

if [ "$WARN" -gt 0 ]; then
  info "Nada roto, pero hay avisos que conviene revisar."
  exit 0
fi

ok "Todo en orden."
