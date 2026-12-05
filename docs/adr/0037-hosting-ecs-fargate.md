# ADR-0037: Hosting de la aplicación en ECS Fargate con ALB y RDS

- **Estado:** Aceptada
- **Fecha:** 2026-12-05
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0016](0016-configuracion-runtime-del-frontend-y-validacion-estricta-en-prod.md), [ADR-0023](0023-imagenes-docker-y-perfil-staging.md), [ADR-0024](0024-actuator-en-un-puerto-de-management-separado.md), [ADR-0036](0036-entorno-staging-con-state-separado.md)

## Contexto

La SPA y el backend solo corrían en local (o detrás de un túnel de Cloudflare). `staging`
tenía únicamente el stack de procesamiento de imágenes; no existía un backend desplegado al
que la Lambda pudiera entregar el callback. Para validar el flujo completo hacía falta un
entorno con URL pública, TLS, base de datos y secretos.

La cuenta está en el plan gratuito de la nueva experiencia de AWS: hay crédito limitado, una
sola región (`us-east-2`) y **no** hay AWS Organizations, así que no se pueden separar
entornos en cuentas distintas. La prioridad es aprender el ciclo real (build, deploy, DNS,
TLS, migraciones) sin quemar el crédito en un clúster sobredimensionado.

## Decisión

«Desplegamos la aplicación en **ECS Fargate** con dos servicios (API y SPA) detrás de un **ALB**
con routing por path, **RDS PostgreSQL** privado, **Secrets Manager** para credenciales y
**Cloudflare + ACM** para DNS y TLS. Primero staging; producción replica el mismo módulo.»

- Un solo origen: `https://<dominio>` sirve la SPA y `/api/*` va a la API.
- Las tareas ECS viven en subredes públicas para evitar el coste del NAT; RDS en privadas.
- `/healthz` en el puerto 8080 es el health check HTTP del ALB; Actuator sigue en 8081 sin
  publicarse.
- Migraciones Liquibase con una sola tarea y `deployment_minimum_healthy_percent = 0`.
- Secretos (`DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, admin inicial) en Secrets Manager;
  el task role accede a S3 sin claves estáticas.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| EC2 + Docker Compose | Barato y simple | Parcheo, reinicios, TLS y health checks a mano | No enseña el ciclo gestionado |
| EKS | Estándar de industria | Control plane y complejidad desproporcionados para un laboratorio | Coste y operación |
| AWS App Runner | Menos piezas | Menos control de red/ALB y del ciclo ECS | No encaja con el objetivo de aprender Fargate/ALB |
| Un solo contenedor (SPA + API) | Un servicio | Acopla builds y escala; nginx + JVM en la misma imagen | Mala separación |
| Fargate + ALB + RDS (elegida) | Ciclo real, same-origin, escalable | ~$70/mes y varias piezas | — |

## Consecuencias

- **Positivas:** staging pasa a tener URL pública, TLS, base de datos y callback real; el
  mismo módulo sirve para prod; se practica ECR, ECS, ALB, ACM, RDS y Secrets Manager.
- **Negativas / deuda asumida:**
  - Sin NAT: las tareas tienen IP pública (SG restringido al ALB); en prod conviene NAT o
    subredes privadas con endpoints.
  - RDS single-AZ y `deletion_protection = false` en el laboratorio.
  - Los secretos generados por Terraform quedan en el state (sensitive).
  - El deploy de la app aún es manual; el CI llega en la fase siguiente.
  - El plan gratuito no soporta Organizations: la separación es por VPC y prefijo.
- **Neutras:** Actuator no se publica; `/healthz` es un endpoint mínimo sin acceso a BD.

## Referencias

- [`../../terraform/README.md`](../../terraform/README.md)
- [`../operations/deployment.md`](../operations/deployment.md)
- [`../../terraform/modules/app-hosting`](../../terraform/modules/app-hosting)
