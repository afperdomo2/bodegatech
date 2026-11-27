#!/usr/bin/env bash
# Borra el state local y los artefactos de un run contra el emulador.
set -euo pipefail

repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
env_dir="$repo/terraform/environments/dev"

rm -f "$env_dir"/terraform.tfstate \
      "$env_dir"/terraform.tfstate.* \
      "$env_dir"/emulator.tfplan \
      "$env_dir"/zz_emulator_override.tf

echo "State local y plan eliminados en $env_dir"
