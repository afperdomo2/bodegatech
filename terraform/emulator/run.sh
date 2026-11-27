#!/usr/bin/env bash
# Ejecuta Terraform contra el emulador local del compose de desarrollo.
#
# Uso:
#   terraform/emulator/run.sh plan      # init + validate + plan
#   terraform/emulator/run.sh apply     # init + validate + plan + apply
#   terraform/emulator/run.sh destroy   # destroy de lo aplicado en el emulador
#
# El state es local (environments/dev/terraform.tfstate); el bucket S3 real de
# state no se toca.
set -euo pipefail

action="${1:-apply}"
repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
env_dir="$repo/terraform/environments/dev"
override="$env_dir/zz_emulator_override.tf"

# shellcheck source=env.sh
source "$repo/terraform/emulator/env.sh" 9297

# Guard: confirma por STS que el endpoint es el emulador antes de tocar nada.
account="$(curl -sf --cacert "$AWS_CA_BUNDLE" -X POST "$AWS_ENDPOINT_URL/" \
  -d 'Action=GetCallerIdentity&Version=2011-06-15' \
  | sed -n 's:.*<Account>\([0-9]*\)</Account>.*:\1:p')"

if [ "$account" != "000000000000" ]; then
  echo "El endpoint $AWS_ENDPOINT_URL no es el emulador (account='${account:-}'). Abortando." >&2
  exit 1
fi

cp "$repo/terraform/emulator/emulator.tf" "$override"
trap 'rm -f "$override"' EXIT

cd "$env_dir"
terraform init -reconfigure -input=false
terraform validate

case "$action" in
  plan)
    terraform plan -input=false -out=emulator.tfplan
    ;;
  apply)
    terraform plan -input=false -out=emulator.tfplan
    terraform apply -input=false emulator.tfplan
    ;;
  destroy)
    terraform plan -destroy -input=false -out=emulator.tfplan
    terraform apply -input=false emulator.tfplan
    ;;
  output)
    terraform output
    ;;
  *)
    echo "Acción no válida: $action (plan|apply|destroy)" >&2
    exit 2
    ;;
esac
