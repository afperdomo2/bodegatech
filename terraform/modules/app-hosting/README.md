# Módulo `app-hosting`

Ejecuta la API y la SPA en **ECS Fargate** detrás de un **ALB** con TLS, con **RDS PostgreSQL**
privado y secretos en **Secrets Manager**. Es el módulo que convierte las imágenes de ECR en la
aplicación desplegada.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/modules/app-hosting-dark.png">
  <img alt="Cloudflare e Internet como contexto, ALB con routing a SPA y API en Fargate, RDS privado, ECR, Secrets Manager, CloudWatch y S3" src="../../../docs/images/terraform/modules/app-hosting.png">
</picture>

> Internet y Cloudflare (fuera del grupo **AWS Cloud**) son **contexto**, igual que el bucket S3,
> que crea el módulo `image-processing`. El certificado ACM y el DNS de Cloudflare se crean en el
> entorno, no en este módulo; aquí solo llegan como `certificate_arn` y `cloudflare_proxied`.

## Recursos

| Pieza | Qué hace |
|---|---|
| **ECR** | Dos repositorios (`api`, `spa`), escaneo al push y retención de las últimas 10 imágenes |
| **ECS cluster** | Cluster Fargate con dos servicios y dos task definitions |
| **API** | Contenedor Spring Boot, puertos `8080` (tráfico) y `8081` (Actuator interno) |
| **SPA** | Contenedor Nginx, puerto `8080`, sirve `config.json` generado al arrancar |
| **ALB** | Internet-facing, `:443` con ACM, `:80` redirige a HTTPS |
| **RDS** | PostgreSQL 16 en subred privada, single-AZ, cifrado, backups de 1 día |
| **Secrets Manager** | `DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, contraseña del admin inicial |
| **IAM** | Execution role (ECR, logs, secretos) y task role (S3 de imágenes) |
| **CloudWatch Logs** | Un log group por servicio |

## Routing del ALB

| Regla | Destino |
|---|---|
| `/*` (default) | Target group **spa** → Nginx `:8080` |
| `/api/*` | Target group **api** → Spring Boot `:8080` |
| `/actuator/*` | Respuesta fija **404** (no se publica Actuator) |

Ambos target groups son de tipo `ip` (obligatorio en Fargate `awsvpc`), puerto `8080`, health check
HTTP `GET /healthz` cada 30 s. El health check de la **tarea** es distinto: ECS consulta
`127.0.0.1:8081/actuator/health/liveness`, porque el ALB no necesita hablar con el puerto de
management.

## Flujo de una petición

```
Cloudflare DNS → ALB :443 (TLS con ACM)
  ├── /*      → Nginx :8080  → index.html + config.json
  └── /api/*  → Spring Boot :8080
                     ├── RDS :5432
                     ├── Secrets Manager (inyectados al arrancar)
                     └── S3 de imágenes (task role, sin claves estáticas)
```

La SPA y la API comparten origen (`https://<domain_name>`), así que las cookies de sesión y CSRF
funcionan sin CORS de navegador. `API_URL` del contenedor SPA apunta a `https://<domain_name>/api`.

## Entradas y salidas

Entradas principales: red (`vpc_id`, subredes, SGs), `domain_name`, `certificate_arn`, bucket de
imágenes, `api_image_tag`, `spa_image_tag`, `desired_count`, tamaños de tarea, `db_instance_class`,
`internal_api_key`, `admin_bootstrap_enabled` y `cloudflare_proxied`.

Salidas: `alb_dns_name` (destino del CNAME de Cloudflare), `api_url`, `spa_url`, URLs de ECR,
`rds_address`, `rds_port`, ARN del secreto de la BD y `admin_password` (sensible).

## Operación

- **Una tarea por servicio** (`desired_count = 1`): las sesiones viven en memoria. Para escalar a
  dos o más tareas hace falta Spring Session JDBC.
- **Liquibase** corre al arrancar. El servicio usa `deployment_minimum_healthy_percent = 0` y
  `maximum = 100` para que no haya dos tareas migrando a la vez; el circuit breaker revierte si la
  nueva tarea no queda sana.
- **Imágenes:** los `tfvars` usan `latest` por defecto y ECR es mutable; para despliegues
  reproducibles conviene un tag por SHA de commit.
- **RDS single-AZ**, `deletion_protection = false` y backups de 1 día: configuración de laboratorio.
  Producción debe endurecerlo.

Lo compone [`staging`](../../environments/staging/README.md). Decisión y contexto:
[ADR-0037](../../../docs/adr/0037-hosting-ecs-fargate.md).
