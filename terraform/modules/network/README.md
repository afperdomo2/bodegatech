# Módulo `network`

VPC, subredes y security groups que comparten el ALB, las tareas ECS y RDS. Lo usan
`staging` y (cuando se cablee) `prod`; `dev` no lo necesita porque no tiene hosting.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../../../docs/images/terraform/modules/network-dark.png">
  <img alt="VPC con dos subredes públicas para el ALB y las tareas ECS, dos privadas para RDS, Internet Gateway y security groups" src="../../../docs/images/terraform/modules/network.png">
</picture>

## Qué crea

- **VPC** (`10.20.0.0/16` por defecto) con DNS y hostnames habilitados.
- **Dos subredes públicas** (`/24`) en dos AZ, con ruta por defecto al Internet Gateway.
- **Dos subredes privadas** (`/24`) en dos AZ, **sin NAT**: solo tienen la ruta local de la VPC.
- **Security groups** separados para ALB, ECS y RDS.
- No crea el ALB, las tareas ni RDS: solo la red y los grupos que esos recursos reciben como
  variables.

## Reglas de tráfico

| Origen | Destino | Puerto | Security group |
|---|---|---|---|
| Internet | ALB | 80 y 443 | `alb` |
| ALB | tareas ECS | 8080 | `ecs` |
| Tareas ECS | RDS PostgreSQL | 5432 | `rds` |
| Tareas ECS | ECR, CloudWatch, S3, Secrets Manager | salida | `ecs` (egress) |

El puerto **8081 (Actuator) no se abre**: solo se consulta desde dentro de la tarea. El ALB es el
único punto de entrada; el security group de ECS no acepta tráfico de internet.

## Decisión: sin NAT

Las tareas ECS viven en subredes **públicas** con IP pública para salir a ECR, CloudWatch y S3 sin
pagar un NAT Gateway. La seguridad no depende de que la IP sea privada, sino de que el security
group solo permita 8080 desde el ALB. Es una decisión de laboratorio/coste documentada en
[ADR-0037](../../../docs/adr/0037-hosting-ecs-fargate.md); en producción conviene NAT o VPC
endpoints y tareas en subredes privadas.

## Entradas y salidas

- Entradas: `org_name`, `project_name`, `environment`, `vpc_cidr`, `az_count` (debe ser 2).
- Salidas: `vpc_id`, `public_subnet_ids`, `private_subnet_ids`, `alb_security_group_id`,
  `ecs_security_group_id`, `rds_security_group_id`.

El consumidor principal es [`app-hosting`](../app-hosting/README.md). El entorno que lo compone
hoy es [`staging`](../../environments/staging/README.md).
