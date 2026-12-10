# Entorno `staging`

Staging es el único entorno que hoy tiene **hosting completo**: dominio público, TLS, ALB, dos
servicios Fargate, RDS, secretos y el stack de imágenes. Sirve para probar el ciclo real antes de
producción.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/environments/staging-dark.png">
  <img alt="Cloudflare DNS a ALB con TLS, ALB a SPA y API en ECS Fargate, API a RDS privado, con ACM, ECR, Secrets Manager, CloudWatch, S3 y el callback de Lambda" src="../../../docs/images/terraform/environments/staging.png">
</picture>

## Módulos que lo componen

| Módulo | Qué aporta | Diagrama |
|---|---|---|
| [`network`](../../modules/network/README.md) | VPC, subredes y security groups (sin NAT) | Sí |
| [`app-hosting`](../../modules/app-hosting/README.md) | ECR, ECS Fargate, ALB, RDS, Secrets Manager, logs | Sí |
| [`image-processing`](../../modules/image-processing/README.md) | S3, SQS, Lambda, SNS y alarmas | Sí |
| ACM + Cloudflare | Certificado TLS y CNAME del dominio | En este diagrama |

Se usa **un diagrama de extremo a extremo por entorno** en vez de uno por módulo: lo que hay que
entender aquí es cómo se conectan las piezas (DNS → ALB → Fargate → RDS) y dónde entra el callback
de la Lambda. El detalle interno de cada pieza está en su README.

## Flujo

```
Cloudflare DNS (CNAME al ALB, proxied = false)
  → ALB :443 (TLS con ACM)
      ├── /*      → SPA (Nginx :8080)  → config.json
      └── /api/*  → API (Spring Boot :8080)
                        ├── RDS PostgreSQL :5432 (subred privada)
                        └── S3 de imágenes (task role)

Lambda de imágenes → https://<dominio>/api/product-images/.../processed
```

- **Mismo origen**: la SPA y la API comparten `https://<domain_name>`; el navegador no necesita CORS.
- **Actuator no se publica**: vive en `:8081` dentro de la tarea; `/actuator/*` en el ALB responde
  404 y el target group usa `GET /healthz` en `:8080`.
- **Cloudflare en modo DNS-only** (`cloudflare_proxied = false`): el cliente conecta directo al ALB
  y TLS lo termina el ALB. Si se activa el proxy, hay que revisar el modo SSL/TLS y restringir el
  security group del ALB a los rangos de Cloudflare.
- **Sin NAT**: las tareas están en subredes públicas con IP pública para salir a ECR, CloudWatch y
  S3; el security group solo permite 8080 desde el ALB.

> El diagrama muestra la capa de hosting (DNS → ALB → Fargate → RDS). El detalle S3 → SQS → Lambda
> del procesamiento de imágenes está en el diagrama del
> [módulo `image-processing`](../../modules/image-processing/README.md); aquí solo se ve el bucket
> S3 y el callback que entra por `/api/*`.

## Despliegue

El orden recomendado está en el [README raíz de Terraform](../../README.md):

1. Completar `terraform.tfvars` (`domain_name`, `cloudflare_zone_id`, `cloudflare_api_token`,
   `internal_api_key`) con `desired_count = 0`.
2. `terraform init && terraform plan -out=staging.tfplan && terraform apply staging.tfplan`.
3. Construir y publicar las imágenes en ECR (`api` y `spa`).
4. `terraform apply -var desired_count=1 -var api_image_tag=<tag> -var spa_image_tag=<tag>`.
5. Para el primer admin: `admin_bootstrap_enabled = true` y `admin_email`, aplicar, leer
   `terraform output -raw admin_password` y volver a `false`.

Los outputs `spa_url` y `api_url` confirman las URLs públicas.

## Variables y operación

- `domain_name`, `cloudflare_zone_id`, `cloudflare_api_token` e `internal_api_key` son obligatorias;
  `cloudflare_api_token` es sensible y no se versiona.
- `desired_count = 1`: una tarea por servicio. Las sesiones son en memoria; para escalar hace falta
  Spring Session JDBC.
- RDS es **single-AZ**, con backups de 1 día y `deletion_protection = false`: es un laboratorio.
- `api_image_tag`/`spa_image_tag` usan `latest` por defecto; para deploys reproducibles, usa un SHA.
- Coste aproximado 24/7: **~$70/mes** (ALB, Fargate, IPv4 públicas, RDS, secretos y logs). Con
  `desired_count = 0` fuera de horario baja.

## Relacionado

- [ADR-0037](../../../docs/adr/0037-hosting-ecs-fargate.md) (ECS Fargate + ALB + RDS).
- [ADR-0036](../../../docs/adr/0036-entorno-staging-con-state-separado.md) (state separado).
- [`docs/operations/configuration.md`](../../../docs/operations/configuration.md) (catálogo de
  variables) y [`docs/operations/deployment.md`](../../../docs/operations/deployment.md).
- [`prod`](../prod/README.md): hoy solo tiene `image-processing`; el hosting está pendiente.
