# Entorno `dev`

`dev` es el único entorno donde la aplicación **no** está desplegada en AWS. Terraform solo crea el
procesamiento de imágenes; el backend, la SPA y PostgreSQL corren en la máquina local. La Lambda
llega al backend por un túnel de Cloudflare.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/environments/dev-dark.png">
  <img alt="Local: PostgreSQL en Docker, backend Spring Boot, SPA Angular y túnel de Cloudflare. AWS dev: S3, SQS y Lambda con callback por HTTPS y WebP de vuelta a S3" src="../../../docs/images/terraform/environments/dev.png">
</picture>

## Qué despliega Terraform

Solo el módulo [`image-processing`](../../modules/image-processing/README.md):

- bucket S3, cola SQS + DLQ, Lambda Node.js y alarmas/SNS;
- `backend_api_url` apunta al **túnel** (`https://<algo>.trycloudflare.com`), no a un ALB;
- `allowed_origins` incluye `http://localhost:4200`.

No crea VPC, ALB, ECS ni RDS. Esos módulos viven en `staging` y en el futuro `prod`.

## Cómo se ejecuta

```bash
# Base de datos local
docker compose -f compose.dev.yml up -d

# Backend con perfil dev (aplica Liquibase + seed)
./gradlew bootRun

# SPA
cd frontend && pnpm start
```

El callback de la Lambda necesita que el backend sea accesible desde internet. Para eso:

```bash
make tunnel
# copiar la URL https://*.trycloudflare.com en terraform/environments/dev/terraform.tfvars
# como backend_api_url (sin /api), y aplicar:
make tf-plan && make tf-apply
```

La URL del quick tunnel cambia en cada arranque: si la Lambda deja de actualizar imágenes, revisa
que `backend_api_url` siga vigente (`make aws-doctor` ayuda a diagnosticarlo).

## Variables

| Variable | Obligatoria | Nota |
|---|---|---|
| `backend_api_url` | Sí | URL del túnel, sin `/api` |
| `internal_api_key` | Sí (sensible) | Debe coincidir con `API_KEY` del `.env` local |
| `allowed_origins` | No | `["http://localhost:4200"]` por defecto |
| `alarm_emails` | No | Vacío = alarmas sin suscriptores |

La app local usa `SPRING_PROFILES_ACTIVE=dev` y el `.env` de la raíz. En AWS no se lee `.env`: eso
es exclusivo del perfil `dev`.

## Relacionado

- [README raíz de Terraform](../../README.md) para `init/plan/apply` y outputs.
- [`staging`](../staging/README.md) como ejemplo de hosting completo.
- [`docs/operations/deployment.md`](../../../docs/operations/deployment.md) para build, Docker y
  variables.
