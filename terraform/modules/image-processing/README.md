# Módulo `image-processing`

Procesa las imágenes de producto: recibe el original en S3, genera thumbnail y medium en WebP y
avisa al backend. Es el único módulo que se despliega en **los tres entornos**, incluido `dev`.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/modules/image-processing-dark.png">
  <img alt="Navegador a S3 original, evento a SQS, Lambda que genera WebP en S3 y llama al backend; DLQ, CloudWatch y SNS" src="../../../docs/images/terraform/modules/image-processing.png">
</picture>

> Los dos nodos **Amazon S3** son el mismo bucket: `products/*-original` y `products/*.webp`. El
> backend que recibe el callback es contexto (en `dev` es local; en `staging`/`prod`, el ALB).

## Qué crea

| Recurso | Detalle |
|---|---|
| **S3** | Bucket `{org}-{project}-{env}-uploads`, lectura pública solo en `/products/*` y CORS para la SPA |
| **SQS** | Cola principal con long polling, retención de 1 día y 3 recepciones antes de la DLQ |
| **SQS DLQ** | Mensajes que fallaron tras 3 intentos |
| **Lambda** | Node.js 22, ARM64, 1024 MB, timeout 60 s, disparada por SQS |
| **SNS** | Topic de alarmas con una suscripción por email (si `alarm_emails` no está vacío) |
| **CloudWatch** | Log group, metric filters de éxito/error y alarmas de DLQ, errores, duración y backlog |
| **IAM** | Rol de ejecución con permisos mínimos sobre S3 (`/products/*`), SQS y logs |

## Flujo

1. La SPA pide una URL firmada al backend y sube el original a S3 (`products/<id>/...-original.*`).
2. S3 notifica el `ObjectCreated` a SQS.
3. La Lambda descarga el original, genera `thumb` (200 px) y `medium` (800 px) en WebP.
4. La Lambda sube los WebP al mismo bucket.
5. La Lambda llama a `PATCH {backend_api_url}/api/product-images/{id}/processed` con
   `X-Internal-Api-Key` y los keys generados.
6. Si falla 3 veces, el mensaje pasa a la DLQ y salta la alarma de CloudWatch.

El callback es el único canal Lambda → backend. `backend_api_url` **no** incluye `/api` (la Lambda
lo añade) y `internal_api_key` debe coincidir con `API_KEY` del backend.

## Variables relevantes

| Variable | Nota |
|---|---|
| `backend_api_url` | En `dev`, la URL del túnel de Cloudflare; en `staging`/`prod`, la URL pública del ALB |
| `internal_api_key` | Secreto compartido con el backend; no versionar |
| `allowed_origins` | Orígenes CORS del bucket (la SPA) |
| `webp_quality` | Calidad WebP (1–100) |
| `alarm_emails` | Lista vacía = el topic SNS se crea sin suscriptores |
| `log_retention_days` | 14 en dev/staging, 30 en prod |

Referencias: [ADR-0003](../../../docs/adr/0003-presigned-urls-para-subida-de-imagenes.md) (presigned
URLs), [ADR-0022](../../../docs/adr/0022-alertas-de-cloudwatch-con-sns-y-umbrales-por-evento.md)
(alarmas) y [`docs/architecture.md`](../../../docs/architecture.md) (flujo de imágenes).
