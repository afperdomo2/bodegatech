#!/usr/bin/env bash
# Reporte de cobertura de suites por módulo. Es advisory: no bloquea el build.
# Uso: ./scripts/check-testing.sh [--strict]
#   --strict  sale con código 1 si algún servicio no tiene *ServiceTest.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC="$ROOT/src/main/java/com/afperdomo/bodegatech"
TEST="$ROOT/src/test/java/com/afperdomo/bodegatech"
STRICT="${1:-}"

missing_services=()
while IFS= read -r service; do
  module_dir="$(basename "$(dirname "$(dirname "$service")")")"
  class="$(basename "$service" .java)"
  expected="$TEST/module/$module_dir/${class}Test.java"
  [[ -f "$expected" ]] || missing_services+=("${class} (module/$module_dir)")
done < <(find "$SRC/module" -path '*/service/*.java' -type f | sort)

missing_contracts=()
while IFS= read -r controller; do
  module_dir="$(basename "$(dirname "$(dirname "$controller")")")"
  base="$(basename "$controller" .java)"
  base="${base%Controller}"
  if [[ "$base" == "LambdaCallback" ]]; then
    compgen -G "$TEST/module/$module_dir/*SecurityTest.java" >/dev/null \
      || missing_contracts+=("$base (module/$module_dir)")
  else
    [[ -f "$TEST/module/$module_dir/${base}ApiContractTest.java" ]] \
      || missing_contracts+=("$base (module/$module_dir)")
  fi
done < <(find "$SRC/module" -path '*/controller/*Controller.java' -type f | sort)

echo "== Tests unitarios de servicio =="
if ((${#missing_services[@]} == 0)); then
  echo "OK: todos los servicios tienen *ServiceTest"
else
  printf 'FALTA: %s\n' "${missing_services[@]}"
fi

echo
echo "== Contrato HTTP por controlador =="
if ((${#missing_contracts[@]} == 0)); then
  echo "OK: todos los controladores tienen *ApiContractTest (o *SecurityTest)"
else
  printf 'PENDIENTE: %s\n' "${missing_contracts[@]}"
fi

echo
echo "Inventario y hoja de ruta: $ROOT/docs/backend/testing.md"

if [[ "$STRICT" == "--strict" && ${#missing_services[@]} -gt 0 ]]; then
  exit 1
fi
