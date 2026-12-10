# Entorno `prod`

**Estado actual: producción solo tiene el procesamiento de imágenes.** El hosting de la aplicación
todavía no está cableado en este root: `terraform/environments/prod/main.tf` compone únicamente
`image-processing`. El grupo punteado del diagrama marca lo que falta, no lo que está desplegado.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/environments/prod-dark.png">
  <img alt="Producción actual: S3, SQS, Lambda, DLQ, CloudWatch y SNS. A la izquierda, en punteado, el hosting pendiente: Cloudflare, ALB, Fargate y RDS" src="../../../docs/images/terraform/environments/prod.png">
</picture>

## Qué existe hoy

- [`image-processing`](../../modules/image-processing/README.md): bucket S3, SQS + DLQ, Lambda
  Node.js, SNS y alarmas de CloudWatch.
- State propio en `prod/terraform.tfstate` y `terraform.tfvars` fuera del repositorio.
- `backend_api_url` debe apuntar a la URL pública del backend **cuando exista**; hoy prod no tiene
  ALB ni backend desplegado.

## Qué falta para completar prod

Replicar la composición de [`staging`](../staging/README.md) con `environment = "prod"` y valores
propios:

1. [`network`](../../modules/network/README.md) con una VPC de producción.
2. [`app-hosting`](../../modules/app-hosting/README.md) con ALB, ECS Fargate y RDS.
3. ACM + Cloudflare con el dominio de producción y el CNAME al ALB.
4. `image-processing` apuntando al ALB de producción.

No reutilices el dominio, las imágenes, los secretos ni el `internal_api_key` de staging. Cada
entorno tiene su state, su bucket, su base de datos y sus secretos.

## Endurecimiento antes de abrir prod

| Tema | Staging (laboratorio) | Recomendación prod |
|---|---|---|
| Red de tareas | Subredes públicas + IP pública, sin NAT | Subredes privadas + NAT o VPC endpoints |
| RDS | Single-AZ, backup 1 día, sin deletion protection | Multi-AZ, backups ≥ 7 días, deletion protection |
| Sesiones | 1 tarea, sesiones en memoria | Spring Session JDBC antes de escalar a 2+ tareas |
| Imágenes | Tag `latest`, ECR mutable | Tag por SHA, ECR inmutable |
| Cloudflare | DNS-only | Decidir proxy/WAF y restringir el SG del ALB a Cloudflare |
| Alarmas | SNS si hay emails configurados | Emails reales + alarmas de ALB 5xx y RDS |
| Admin | Bootstrap manual | Crear el admin y retirar `APP_ADMIN_PASSWORD` |

## Cómo se completará

El `main.tf` de prod pasará a componer los mismos módulos que staging, con `environment = "prod"` y
un state separado. El diagrama de staging es la referencia visual; la diferencia serán las variables
de tamaño, el endurecimiento de red/BD y el dominio. El detalle de despliegue está en el
[README raíz de Terraform](../../README.md) y en
[`docs/operations/deployment.md`](../../../docs/operations/deployment.md).

## Relacionado

- [ADR-0036](../../../docs/adr/0036-entorno-staging-con-state-separado.md) (state separado por
  entorno).
- [ADR-0037](../../../docs/adr/0037-hosting-ecs-fargate.md) (hosting elegido).
- [`staging`](../staging/README.md): composición completa que se reutilizará.
