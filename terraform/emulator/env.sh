#!/usr/bin/env bash
# Apunta Terraform y el AWS CLI al emulador local del compose de desarrollo.
#
# Uso:
#   source terraform/emulator/env.sh          # puerto 9297
#   source terraform/emulator/env.sh 9300     # otro puerto
#
# No define credenciales reales: el servicio del compose arranca con "-a off",
# así que el emulador no emite credenciales y acepta peticiones sin firmar.

_emulator_port="${1:-9297}"
_emulator_repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
_emulator_dir="$_emulator_repo/.aws-emulator/$_emulator_port"

if [ ! -f "$_emulator_dir/ca.pem" ]; then
  echo "No existe $_emulator_dir/ca.pem: ¿está arriba el servicio aws-emulator?" >&2
  echo "  docker compose -f compose.dev.yml up -d aws-emulator" >&2
  unset _emulator_port _emulator_repo _emulator_dir
  return 1 2>/dev/null || exit 1
fi

# Las credenciales reales se quedan fuera: nunca deben usarse en este shell.
unset AWS_PROFILE AWS_SESSION_TOKEN AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY

export AWS_ENDPOINT_URL="https://127.0.0.1:$_emulator_port"
export AWS_CA_BUNDLE="$_emulator_dir/ca.pem"
export AWS_REGION="us-east-1"
export AWS_DEFAULT_REGION="us-east-1"
export AWS_EC2_METADATA_DISABLED="true"
export AWS_DISABLE_HOST_PREFIX_INJECTION="true"

if [ -f "$_emulator_dir/emulator_credentials" ]; then
  # Con "-a on" el emulador escribe credenciales propias del run.
  export AWS_SHARED_CREDENTIALS_FILE="$_emulator_dir/emulator_credentials"
else
  # Con "-a off" no hay credenciales; el SDK exige alguna para firmar la petición.
  export AWS_ACCESS_KEY_ID="test"
  export AWS_SECRET_ACCESS_KEY="test"
fi

unset _emulator_port _emulator_repo _emulator_dir
