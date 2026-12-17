# Terraform - BodegaTech AWS Infrastructure

## 📋 Descripción general

Esta configuración de Terraform crea la infraestructura en AWS para el procesamiento automático de imágenes de productos en BodegaTech:

```
S3 (Imagen Original) → S3 Notification → SQS → Lambda → S3 (Thumbnails + Medium) → Backend Webhook
```

## 🏗️ Recursos creados

### Storage
- **S3 Bucket**: `{org}-{project}-{env}-uploads`
  - Almacena imágenes originales y procesadas
  - Política pública de lectura para `/products/*`
  - CORS habilitado para cargas desde el navegador

### Procesamiento
- **SQS Main Queue**: Cola de eventos de S3
  - Long polling habilitado (10s) para optimizar costos
  - 1 día de retención de mensajes
  - 3 reintentos antes de enviar a DLQ

- **SQS DLQ (Dead Letter Queue)**: Para auditoría de fallos
  - Almacena mensajes que fallaron después de 3 reintentos

### Lambda
- **Lambda Function**: Procesador de imágenes
  - Runtime: Node.js 22.x
  - Arquitectura: ARM64 (Graviton2)
  - Timeout: 60 segundos
  - Memory: 1024 MB
  - **Tareas**:
    1. Descarga imagen original desde S3
    2. Genera thumbnail (200x200 WebP)
    3. Genera medium (800x800 WebP)
    4. Sube ambas versiones a S3
    5. Notifica al Backend vía webhook

### IAM
- **Lambda Execution Role**: Permisos específicos
  - `s3:GetObject`, `s3:PutObject` en `/products/*`
  - `sqs:ReceiveMessage`, `sqs:DeleteMessage` en la cola
  - `logs:CreateLogGroup`, `logs:CreateLogStream`, `logs:PutLogEvents`

### Monitoring
- **CloudWatch Logs**: Registro de ejecuciones Lambda
  - Retención: 14 días en dev, 30 en prod

- **CloudWatch Metrics** (namespace `BodegaTech/ImageProcessing`, vía metric filters):
  - `ImageProcessingSuccess`: cuenta las líneas con `IMAGE_PROCESSED`
  - `ImageProcessingError`: cuenta las líneas con `ERROR`
  - Ojo: un **timeout** de la Lambda no imprime `ERROR` (el runtime mata el proceso),
    así que esta métrica no lo detecta. Para eso está la alarma `Errors` de `AWS/Lambda`.

- **CloudWatch Alarms** (todas con `treat_missing_data = notBreaching`):
  - `image-dlq-messages-high`: `Maximum >= 1` en 5 min sobre la DLQ
  - `image-processor-errors-high`: `Sum >= 1` en 5 min sobre `AWS/Lambda Errors`
  - `image-processor-duration-high`: `p95 > 45 s` en 2 periodos de 5 min (timeout: 60 s)
  - `image-queue-backlog`: `Maximum >= 1` visible en la cola principal durante 3 periodos (15 min)
  - Umbrales ajustables con `alarm_dlq_threshold`, `alarm_errors_threshold`,
    `alarm_duration_threshold_ms` y `alarm_backlog_threshold` del módulo

- **SNS (notificaciones)**:
  - Si `alarm_emails` tiene elementos, el módulo crea `{project}-{env}-alarms` y una
    suscripción por email. **Cada destinatario debe confirmar** el correo que envía AWS.
  - Un topic por entorno, N suscripciones. Añadir a alguien = añadir un email a la lista.
  - Con la lista vacía, las alarmas existen pero **no notifican a nadie** (estado por
    defecto de dev).

## 🖥️ Hosting de la aplicación (staging)

`environments/staging` compone, además del stack de imágenes:

- **`network`**: VPC con subredes públicas (ALB y tareas ECS) y privadas (RDS), sin NAT.
- **`app-hosting`**: ECR, ECS Fargate (API y SPA), ALB con TLS, RDS PostgreSQL, Secrets Manager
  y log groups de CloudWatch.
- **ACM + Cloudflare**: certificado validado por DNS y CNAME del dominio.

El ALB sirve la SPA en `/*` y la API en `/api/*`; `/healthz` (puerto 8080) es el health check
HTTP de la API y Actuator sigue en 8081 sin publicarse. Decisión: [ADR-0037](../docs/adr/0037-hosting-ecs-fargate.md).

Detalle, diagrama y despliegue: [`environments/staging/README.md`](environments/staging/README.md).
`prod` hoy solo tiene `image-processing`; su hosting está pendiente:
[`environments/prod/README.md`](environments/prod/README.md).

## 📊 Diagramas por módulo y entorno

Cada módulo tiene un README con el diagrama de sus recursos y contratos; cada entorno tiene un
diagrama de **extremo a extremo**. La separación es deliberada: el entorno se entiende por su flujo
(DNS → ALB → Fargate → RDS), no troceado por módulos; el detalle de cada pieza vive en su módulo.
Las fuentes HTML están en `docs/images/src/terraform/` y los PNG en `docs/images/terraform/`.

| Pieza | README | Diagrama |
|---|---|---|
| `network` | [`modules/network`](modules/network/README.md) | [PNG](../docs/images/terraform/modules/network.png) |
| `app-hosting` | [`modules/app-hosting`](modules/app-hosting/README.md) | [PNG](../docs/images/terraform/modules/app-hosting.png) |
| `image-processing` | [`modules/image-processing`](modules/image-processing/README.md) | [PNG](../docs/images/terraform/modules/image-processing.png) |
| `dev` | [`environments/dev`](environments/dev/README.md) | [PNG](../docs/images/terraform/environments/dev.png) |
| `staging` | [`environments/staging`](environments/staging/README.md) | [PNG](../docs/images/terraform/environments/staging.png) |
| `prod` | [`environments/prod`](environments/prod/README.md) | [PNG](../docs/images/terraform/environments/prod.png) |

Coste aproximado de staging 24/7: ALB ~$18, Fargate ~$27, IPv4 públicas ~$7, RDS ~$14 y
secretos/logs ~$5 → **~$70/mes**. Con `desired_count = 0` fuera de horario baja.

## 🗂️ Estructura

```
terraform/
├── bootstrap/state/                 # Bucket S3 para el state remoto (se aplica una vez)
├── modules/
│   ├── image-processing/            # S3, SQS, Lambda, IAM y CloudWatch (todos los entornos)
│   ├── network/                     # VPC, subredes y security groups (staging/prod)
│   └── app-hosting/                 # ECR, ECS Fargate, ALB, RDS, Secrets Manager y logs
└── environments/
    ├── dev/                         # Variables y state de desarrollo
    ├── staging/                     # Variables y state de preproducción
    └── prod/                        # Variables y state de producción
```

Cada entorno es un root module independiente con su propio state. Los módulos son compartidos.

## 🔧 Configuración

### Prerequisitos

1. **AWS Account** con acceso programático (AWS CLI configurado)
2. **Terraform** >= 1.11 (requerido por el locking nativo de S3)
3. **Credenciales AWS** con permisos para crear S3, SQS, Lambda, IAM, CloudWatch y el bucket de state

### Variables por entorno

Cada entorno tiene su propio `terraform.tfvars` (ignorado por Git). Partir del ejemplo:

```bash
cd terraform/environments/dev
cp terraform.tfvars.example terraform.tfvars
```

| Variable | dev | staging | prod | Descripción |
|---|---|---|---|---|
| `backend_api_url` | Obligatoria | Derivada de `domain_name` | Obligatoria | URL base del backend Spring Boot |
| `internal_api_key` | Obligatoria (sensitive) | Obligatoria (sensitive) | Obligatoria (sensitive) | Header `X-Internal-Api-Key` |
| `allowed_origins` | `["http://localhost:4200"]` | Derivada de `domain_name` | Obligatoria | Orígenes CORS del bucket |
| `region` | `us-east-2` | `us-east-2` | `us-east-2` | Región AWS |
| `org_name` / `project_name` | `afperdomocorp` / `bodegatech` | igual | igual | Nombres base de los recursos |
| `webp_quality` | `80` | `80` | `80` | Calidad WebP (1-100) |
| `alarm_emails` | `[]` | `[]` | `[]` | Emails que reciben las alarmas; el módulo crea el topic SNS |
| `log_retention_days` | `14` | `14` | `30` | Retención de logs CloudWatch |

Variables propias del hosting de staging:

| Variable | Obligatoria / default | Descripción |
|---|---|---|
| `domain_name` | Obligatoria | Dominio público sin esquema (`staging.example.com`) |
| `cloudflare_zone_id` | Obligatoria | ID de la zona DNS |
| `cloudflare_api_token` | Obligatoria (sensitive) | Token con `Zone:DNS:Edit` y `Zone:Zone:Read` |
| `cloudflare_proxied` | `false` | Activa el proxy de Cloudflare y `CF-Connecting-IP` |
| `vpc_cidr` | `10.20.0.0/16` | CIDR de la VPC |
| `desired_count` | `1` | Tareas por servicio ECS (`0` para montar sin arrancar) |
| `api_image_tag` / `spa_image_tag` | `latest` | Tags de las imágenes en ECR |
| `db_instance_class` | `db.t4g.micro` | Clase de RDS |
| `admin_bootstrap_enabled` | `false` | Crea el primer ADMIN; desactivar tras el primer boot |

`force_destroy` no se expone por entorno: el módulo recibe `true` en dev y `false` en staging y prod.

### State remoto

Los entornos usan backend S3 con locking nativo (`use_lockfile = true`):

| Entorno | Key |
|---|---|
| dev | `dev/terraform.tfstate` |
| staging | `staging/terraform.tfstate` |
| prod | `prod/terraform.tfstate` |

El bucket se crea una sola vez con `bootstrap/state`. Si cambias el nombre del bucket, actualízalo en:

- `bootstrap/state/terraform.tfvars`
- `environments/dev/backend.tf`
- `environments/staging/backend.tf`
- `environments/prod/backend.tf`

## 🚀 Deployment

### 1. Crear el bucket de state (una sola vez)

```bash
cd terraform/bootstrap/state
cp terraform.tfvars.example terraform.tfvars
# Ajustar state_bucket_name si hace falta
terraform init
terraform plan -out=state.tfplan
terraform apply state.tfplan
```

> El state de `bootstrap/state` es local. Guárdalo de forma segura; no se versiona.

### 2. Desplegar desarrollo

```bash
cd terraform/environments/dev
cp terraform.tfvars.example terraform.tfvars
# Completar backend_api_url e internal_api_key
terraform init
terraform fmt -recursive
terraform validate
terraform plan -out=dev.tfplan
terraform apply dev.tfplan
```

> Si ya existen recursos creados con la configuración anterior, no ejecutes `apply` directamente: primero impórtalos con `terraform import` (o recrea el entorno dev).

### 3. Desplegar staging

Primero se crea la infraestructura sin arrancar tareas (`desired_count = 0`), después se
publican las imágenes y se levanta la aplicación.

```bash
cd terraform/environments/staging
cp terraform.tfvars.example terraform.tfvars
# Completar domain_name, cloudflare_* e internal_api_key; desired_count = 0
terraform init
terraform validate
terraform plan -out=staging.tfplan
terraform apply staging.tfplan

# Build y push de las dos imágenes (desde la raíz del repo)
AWS_ACCOUNT=$(aws sts get-caller-identity --query Account --output text)
REGISTRY="$AWS_ACCOUNT.dkr.ecr.us-east-2.amazonaws.com"
aws ecr get-login-password --region us-east-2 \
  | docker login --username AWS --password-stdin "$REGISTRY"
docker build --build-arg APP_VERSION=dev -t "$REGISTRY/bodegatech-staging-api:dev" .
docker build -t "$REGISTRY/bodegatech-staging-spa:dev" frontend
docker push "$REGISTRY/bodegatech-staging-api:dev"
docker push "$REGISTRY/bodegatech-staging-spa:dev"

# Arrancar la app
cd terraform/environments/staging
terraform apply -var desired_count=1 -var api_image_tag=dev -var spa_image_tag=dev
```

> El primer arranque aplica Liquibase. Para crear el admin, activa `admin_bootstrap_enabled` y
> `admin_email`, aplica, lee `terraform output -raw admin_password` y vuelve a desactivarlo.
> Las URLs quedan en `terraform output spa_url` y `api_url`.

### 4. Desplegar producción

```bash
cd terraform/environments/prod
cp terraform.tfvars.example terraform.tfvars
# Completar valores reales; NO versionar terraform.tfvars
terraform init
terraform validate
terraform plan -out=prod.tfplan
# Revisar el plan (especialmente destroys/replacements) antes de aplicar
terraform apply prod.tfplan
```

### 5. Obtener outputs

```bash
cd terraform/environments/dev   # o staging / prod
terraform output
```

## 📊 Monitoreo

### Ver logs de la Lambda

```bash
# En tiempo real
aws logs tail /aws/lambda/bodegatech-dev-product-image-processor --follow

# Últimos 100 eventos
aws logs tail /aws/lambda/bodegatech-dev-product-image-processor --max-items 100
```

### Ver métricas en CloudWatch

```bash
START=$(date -u -d '24 hours ago' +%Y-%m-%dT%H:%M:%SZ)
END=$(date -u +%Y-%m-%dT%H:%M:%SZ)

# Éxitos de procesamiento
aws cloudwatch get-metric-statistics \
  --namespace BodegaTech/ImageProcessing \
  --metric-name ImageProcessingSuccess \
  --start-time "$START" --end-time "$END" \
  --period 3600 --statistics Sum

# Errores de procesamiento (solo líneas con ERROR; los timeouts no aparecen aquí)
aws cloudwatch get-metric-statistics \
  --namespace BodegaTech/ImageProcessing \
  --metric-name ImageProcessingError \
  --start-time "$START" --end-time "$END" \
  --period 3600 --statistics Sum
```

### Alarmas y SNS

```bash
# Estado de las alarmas y si tienen destinatario
aws cloudwatch describe-alarms --alarm-name-prefix bodegatech-dev \
  --query 'MetricAlarms[].[AlarmName,StateValue,AlarmActions]' --output table

# Suscripciones del topic (PendingConfirmation = falta pulsar el correo)
aws sns list-subscriptions-by-topic \
  --topic-arn $(terraform output -raw alarm_topic_arn) \
  --query 'Subscriptions[].[Protocol,Endpoint,SubscriptionArn]' --output table
```

**Probar la notificación sin romper nada** (fuerza la alarma a ALARM y SNS la reparte):

```bash
aws cloudwatch set-alarm-state \
  --alarm-name bodegatech-dev-image-dlq-messages-high \
  --state-value ALARM \
  --state-reason "prueba manual de notificacion"
```

La alarma vuelve sola a `OK` en la siguiente evaluación (hasta 5 min).

### Ver mensajes en DLQ

```bash
# --visibility-timeout 0 evita ocultar el mensaje 30 s a otros lectores
aws sqs receive-message \
  --queue-url $(terraform output -raw sqs_dlq_url) \
  --max-number-of-messages 10 \
  --visibility-timeout 0 \
  --message-attribute-names All
```

## 🔄 Flujo de procesamiento

### Paso 1: Frontend sube imagen original a S3 (presigned URL)

```
POST /presigned-urls
Frontend → S3 (img-{uuid}-original.png)
```

### Paso 2: S3 dispara evento a SQS

```
S3 Event: ObjectCreated:* en /products/*
→ SQS Queue (image_processing_queue)
```

### Paso 3: Lambda procesa imagen

```
SQS Message → Lambda Handler
  1. Descarga img-{uuid}-original.png
  2. Genera img-{uuid}-thumb.webp (200x200)
  3. Genera img-{uuid}-medium.webp (800x800)
  4. Sube ambas a S3
  5. Notifica Backend vía PATCH /api/product-images/{uuid}/processed
```

### Paso 4: Backend actualiza BD

```
PATCH /api/product-images/{imageId}/processed
Headers: X-Internal-Api-Key: {internal_api_key}
Body: {
  "thumbnailKey": "products/123/img-uuid-thumb.webp",
  "mediumKey": "products/123/img-uuid-medium.webp",
  "status": "READY"
}
```

### Paso 5: Si hay error

- Lambda falla → SQS reintenta (maxReceiveCount=3)
- Después de 3 reintentos → Mensaje va a DLQ
- CloudWatch Alarm se dispara → Email/SNS

## 🐛 Troubleshooting

### Lambda no se ejecuta

**Síntoma**: No hay logs en CloudWatch

**Solución**:
```bash
# Verificar que la Lambda tenga trigger de SQS
aws lambda list-event-source-mappings \
  --function-name bodegatech-dev-product-image-processor

# Verificar que SQS tenga mensajes
aws sqs get-queue-attributes \
  --queue-url $(terraform output -raw sqs_queue_url) \
  --attribute-names ApproximateNumberOfMessages
```

### Mensajes en DLQ

**Síntoma**: Imágenes no se procesan, hay mensajes en DLQ

**Solución**:
```bash
# Ver contenido de un mensaje
aws sqs receive-message \
  --queue-url $(terraform output -raw sqs_dlq_url) \
  --max-number-of-messages 1

# Depurar: Revisar logs de errores
aws logs filter-log-events \
  --log-group-name /aws/lambda/bodegatech-dev-product-image-processor \
  --filter-pattern "ERROR" \
  --start-time $(($(date +%s) * 1000 - 3600000))
```

### Lambda timeout

**Síntoma**: Error "Task timed out" después de 60 segundos

**Solución**:
- Aumentar `timeout` en `main.tf` (máximo 900s)
- Reducir `webp_quality` para comprimir más rápido
- Verificar conexión de red a S3/Backend

## 📝 Variables de entorno Lambda

| Variable | Descripción | Origen |
|---|---|---|
| `API_URL` | URL del backend Spring Boot | variable |
| `API_KEY` | Clave secreta para header `X-Internal-Api-Key` | variable |
| `S3_BUCKET` | Nombre del bucket S3 | auto |
| `NODE_ENV` | Entorno (dev/staging/prod) | variable |
| `WEBP_QUALITY` | Calidad WebP 1-100 | variable (defecto 80) |

`internal_api_key` debe coincidir con `API_KEY` del backend y con la env `API_KEY` de la Lambda.
`backend_api_url` es la URL pública del backend sin `/api`. El contrato completo de variables está
en [`../docs/operations/configuration.md`](../docs/operations/configuration.md).

## 🔐 Seguridad

- ✅ S3 bucket no permite acceso público de escritura (solo lectura en `/products/*`)
- ✅ Lambda tiene permisos mínimos (IAM principle of least privilege)
- ✅ Webhook del Backend se autentifica con header `X-Internal-Api-Key`
- ✅ Mensajes fallidos se auditan en DLQ
- ✅ Logs se retienen solo 14 días

## 💰 Costos estimados (mes)

| Recurso | Estimación | Notas |
|---|---|---|
| S3 Storage | $0.50 | 100 imágenes/día × 3 versiones × 30 días × tamaño promedio |
| S3 Requests | $0.10 | PUTs y GETs |
| SQS | $0.10 | ~3K mensajes/mes con long polling |
| Lambda | $0.50 | ~3K invocaciones × 1GB × 30s promedio |
| CloudWatch | $2.00 | Logs + métricas + alarms |
| **Total** | **~$3.20** | Proyecto pequeño (100-200 imágenes/día) |

## 📚 Referencias

- [AWS Lambda Documentation](https://docs.aws.amazon.com/lambda/)
- [AWS SQS Documentation](https://docs.aws.amazon.com/sqs/)
- [Sharp Image Processing](https://sharp.pixelplumbing.com/)
- [AWS SDK for JavaScript v3](https://docs.aws.amazon.com/sdk-for-javascript/)

---

**Última actualización**: Diciembre 2026
**Mantenedor**: BodegaTech Team
