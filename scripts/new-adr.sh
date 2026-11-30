#!/usr/bin/env bash
# Crea un ADR nuevo en docs/adr a partir de docs/adr/template.md.
# Calcula el siguiente número, genera el slug y rellena la plantilla.
# Uso: ./scripts/new-adr.sh "Título de la decisión"
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ADR_DIR="$ROOT/docs/adr"
TEMPLATE="$ADR_DIR/template.md"
TITLE="${1:-}"

if [[ -z "$TITLE" ]]; then
  echo 'Uso: ./scripts/new-adr.sh "Título de la decisión"' >&2
  exit 1
fi

if [[ ! -f "$TEMPLATE" ]]; then
  echo "Falta la plantilla: $TEMPLATE" >&2
  exit 1
fi

last="$(find "$ADR_DIR" -maxdepth 1 -type f -name '[0-9][0-9][0-9][0-9]-*.md' -printf '%f\n' | sort | tail -n 1)"
next=1
if [[ -n "$last" ]]; then
  next=$((10#${last%%-*} + 1))
fi
number="$(printf '%04d' "$next")"

slug="$(printf '%s' "$TITLE" \
  | { iconv -f UTF-8 -t ASCII//TRANSLIT 2>/dev/null || cat; } \
  | tr '[:upper:]' '[:lower:]' \
  | sed -E 's/[^a-z0-9]+/-/g; s/^-+//; s/-+$//')"

if [[ -z "$slug" ]]; then
  echo "El título no produce un slug válido: $TITLE" >&2
  exit 1
fi

file="$ADR_DIR/$number-$slug.md"
if [[ -e "$file" ]]; then
  echo "Ya existe: ${file#"$ROOT"/}" >&2
  exit 1
fi

escaped_title="$(printf '%s' "$TITLE" | sed -e 's/[&|\\]/\\&/g')"
today="$(date +%F)"

sed -e "s|{{NUMERO}}|$number|g" \
    -e "s|{{TITULO}}|$escaped_title|g" \
    -e "s|{{FECHA}}|$today|g" \
    "$TEMPLATE" > "$file"

echo "Creado: ${file#"$ROOT"/}"
echo "Recuerda añadirlo al índice de docs/adr/README.md"
