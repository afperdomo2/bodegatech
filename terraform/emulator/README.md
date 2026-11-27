# Entorno local con AWS Emulator

Permite crear la infraestructura del módulo `image-processing` en el emulador de
AWS local (servicio `aws-emulator` de `compose.dev.yml`) sin cuenta de AWS ni
credenciales reales.

> El emulador guarda todo en memoria: al reiniciar el contenedor se pierden los
> recursos y hay que limpiar el state local (`./clean.sh`) antes de volver a aplicar.

## Cómo funciona

- `env.sh` apunta Terraform y el AWS CLI a `https://127.0.0.1:9297` con el CA de
  `.aws-emulator/9297/ca.pem` y credenciales dummy (el compose arranca con `-a off`).
- `emulator.tf` se copia como `environments/dev/zz_emulator_override.tf` solo
  durante la ejecución: cambia el backend a local y añade los `skip_*` que evitan
  el uso de S3 Control (limitación del provider v6 con emulador).
- `run.sh` comprueba por STS que el endpoint devuelve la cuenta `000000000000`
  antes de tocar nada, y elimina el override al terminar.

## Uso

```bash
# 1. Emulador arriba
docker compose -f compose.dev.yml up -d

# 2. Crear la infraestructura
terraform/emulator/run.sh apply

# 3. Ver outputs / comprobar idempotencia
terraform/emulator/run.sh output
terraform/emulator/run.sh plan     # debe decir "No changes"

# 4. Destruir (con el emulador vivo) y limpiar el state local
terraform/emulator/run.sh destroy
./terraform/emulator/clean.sh
```

## Limitaciones encontradas

- **`CreateFunction` con paquetes grandes**: el emulador responde `413` cuando el
  ZIP supera ~16 MiB ([issue #468](https://github.com/aws/aws-emulator/issues/468)).
  El paquete de la Lambda pesa 19 MB por los binarios nativos de `sharp`
  (`@img`, 32 MB sin comprimir). El override añade
  `package_excludes = ["node_modules/@img/**"]` al módulo (variable nueva,
  default vacío) y el ZIP baja a 4.5 MB. En AWS el paquete completo no cambia.
- **La Lambda no se ejecuta**: el código corre dentro del contenedor del
  emulador, `sharp` está instalado para `arm64` y el contenedor es `x86_64`
  (además de que subir el paquete completo vuelve a superar el límite de 16 MiB).
  Este flujo valida creación/lectura de recursos, no el procesamiento E2E.
- **`allowed_account_ids`** no es compatible con `skip_requesting_account_id`
  (el provider compara contra un account id vacío), así que el guard vive en
  `run.sh` (comprobación STS por `curl`).

## Qué NO cubre

- **IAM**: el emulador no evalúa políticas; no sirve para probar permisos.
- **Estado**: no hay persistencia entre reinicios del contenedor.
- **Una región/cuenta**: `us-east-1` y `000000000000`.
- **Fidelidad**: operaciones no implementadas responden `501 NotImplemented`.
- **End-to-end**: la Lambda se ejecuta dentro del contenedor; haría falta
  `host.docker.internal:host-gateway` para el webhook y `sharp` compilado para
  `x86_64`, además de un paquete menor de 16 MiB (ver limitaciones).

## Volver a AWS real

Sin el override, `environments/dev` sigue usando el backend S3 y el provider
apunta a AWS. El guard de `run.sh` y las credenciales dummy existen solo durante
este flujo; no los copies a `providers.tf`.
