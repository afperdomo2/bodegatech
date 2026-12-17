# 🧾 ADRs — Registro de decisiones de arquitectura

> [← Documentación](../README.md)

Un **ADR** (*Architecture Decision Record*) es un documento corto que registra una decisión
técnica importante: el contexto en que se tomó, las alternativas que se consideraron y las
consecuencias de elegirla. Sirve para que en seis meses alguien (una persona o un agente) sepa
**por qué** el proyecto es como es, sin tener que reconstruirlo desde el código.

Esta carpeta es el **registro canónico** del porqué. El código y los demás documentos de `docs/`
describen el qué; cuando un ADR y otra fuente discrepan sobre el motivo de una decisión, manda el
ADR.

---

## 📚 Índice

| ADR | Decisión | Estado | Fecha |
|-----|----------|--------|-------|
| [0001](0001-errores-rfc-9457.md) | Errores con RFC 9457 `ProblemDetail` en vez de envelope | Aceptada | 2026-11-30 |
| [0002](0002-liquibase-en-vez-de-flyway.md) | Liquibase como motor de migraciones + `ddl-auto: validate` | Aceptada | 2026-11-30 |
| [0003](0003-presigned-urls-para-subida-de-imagenes.md) | Subida directa a S3 con presigned URLs | Aceptada | 2026-11-30 |
| [0004](0004-paged-response-propio.md) | `PagedResponse` propio en vez de `Page` de Spring | Aceptada | 2026-11-30 |
| [0005](0005-prefijo-api-explicito-sin-context-path.md) | Prefijo `/api/**` explícito por controlador, sin `context-path` | Aceptada | 2026-11-30 |
| [0006](0006-testcontainers-para-tests-de-integracion.md) | Testcontainers con PostgreSQL real para tests de integración | Aceptada | 2026-11-30 |
| [0007](0007-licencia-polyform-noncommercial.md) | Licencia PolyForm Noncommercial 1.0.0 (uso no comercial) | Aceptada | 2026-11-30 |
| [0008](0008-flujo-de-ramas-develop-y-main.md) | Flujo de ramas `develop` → `main` con PR y checks obligatorios | Aceptada | 2026-11-30 |
| [0009](0009-versionado-y-releases-con-semantic-release.md) | Versionado y releases automáticas con semantic-release | Aceptada | 2026-11-30 |
| [0010](0010-autenticacion-con-sesion-http-only.md) | Autenticación con sesión `HttpOnly` y remember-me persistente | Aceptada | 2026-11-30 |
| [0011](0011-gestion-de-usuarios-multi-rol-y-soft-delete.md) | Gestión de usuarios con multi-rol, soft delete y autorización por método | Aceptada (reset sustituido por 0012) | 2026-12-01 |
| [0012](0012-autoservicio-de-perfil-y-contrasena.md) | Autoservicio de perfil y contraseña; sin reset administrativo | Aceptada | 2026-12-01 |
| [0013](0013-endpoint-agregado-de-dashboard.md) | Endpoint agregado de solo lectura para el dashboard | Aceptada | 2026-12-01 |
| [0014](0014-endpoint-agregado-de-reportes.md) | Endpoint agregado de reportes con comparación de periodos | Aceptada | 2026-12-01 |
| [0015](0015-endurecimiento-de-la-configuracion-de-arranque.md) | Perfil explícito, `API_KEY` no vacía y credenciales AWS por cadena por defecto | Aceptada | 2026-12-01 |
| [0016](0016-configuracion-runtime-del-frontend-y-validacion-estricta-en-prod.md) | Configuración runtime del frontend y validación estricta en producción | Aceptada | 2026-12-01 |
| [0017](0017-publicacion-de-cobertura-en-codecov.md) | Publicación de cobertura en Codecov con OIDC | Aceptada | 2026-12-01 |
| [0018](0018-target-auto-en-codecov.md) | Target de Codecov en `auto` por diferencia de métrica | Aceptada | 2026-12-01 |
| [0019](0019-pruebas-e2e-playwright.md) | Pruebas E2E con Playwright contra backend real | Aceptada | 2026-12-02 |
| [0020](0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md) | Cuatro roles y autorización explícita por endpoint, documentada en OpenAPI | Aceptada | 2026-12-02 |
| [0021](0021-alertas-de-dependabot-sin-actualizaciones-automaticas.md) | Alertas de Dependabot sin actualizaciones automáticas | Aceptada | 2026-12-02 |
| [0022](0022-alertas-de-cloudwatch-con-sns-y-umbrales-por-evento.md) | Alarmas de CloudWatch con SNS por email y umbral de un evento | Aceptada | 2026-12-02 |
| [0023](0023-imagenes-docker-y-perfil-staging.md) | Imágenes Docker multi-stage y perfil `staging` | Aceptada (Actuator movido por 0024) | 2026-12-02 |
| [0024](0024-actuator-en-un-puerto-de-management-separado.md) | Actuator en un puerto de management separado (`8081`) | Aceptada | 2026-12-02 |
| [0025](0025-metricas-base-con-micrometer-y-prometheus.md) | Métricas base con Micrometer y Prometheus (pull en `:8081`) | Aceptada | 2026-12-03 |
| [0026](0026-stack-local-de-observabilidad-con-prometheus-alertmanager-y-grafana.md) | Stack local de observabilidad en un Compose independiente | Aceptada | 2026-12-03 |
| [0027](0027-logs-estructurados-y-envio-local-con-alloy-y-loki.md) | Logs JSON y envío local con Alloy y Loki | Aceptada | 2026-12-03 |
| [0028](0028-persistencia-de-sesiones-de-tomcat-en-desarrollo.md) | Persistencia de sesiones de Tomcat solo en `dev` | Aceptada | 2026-12-04 |
| [0029](0029-alertas-de-sintomas-y-sonda-externa-diferida.md) | Alertas de síntomas en Prometheus y sonda externa diferida | Aceptada | 2026-12-04 |
| [0030](0030-receptor-de-alertas-local-con-mailpit-e-inhibiciones.md) | Receptor local con Mailpit e inhibiciones de síntomas | Aceptada | 2026-12-04 |
| [0031](0031-limite-de-body-y-timeouts-de-peticion.md) | Límite de body (1 MB) y timeouts de conexión, query y S3 | Aceptada | 2026-12-04 |
| [0032](0032-rate-limiting-y-proteccion-de-fuerza-bruta.md) | Rate limiting por IP y bloqueo temporal por cuenta en autenticación | Aceptada | 2026-12-04 |
| [0033](0033-idempotencia-en-post-con-tabla-de-claves.md) | Idempotencia en POST con tabla de claves y cabecera `Idempotency-Key` | Aceptada | 2026-12-04 |
| [0034](0034-validacion-estricta-de-entrada-y-denegacion-por-defecto.md) | Validación estricta de entrada (longitudes, listas, `q` y campos desconocidos) y deny-by-default | Aceptada | 2026-12-04 |
| [0035](0035-datos-semilla-solo-en-desarrollo.md) | Datos semilla solo en el entorno de desarrollo (renumerado desde 0015) | Aceptada | 2026-12-01 |
| [0036](0036-entorno-staging-con-state-separado.md) | Entorno staging con state separado y sin hosting todavía | Aceptada | 2026-12-05 |
| [0037](0037-hosting-ecs-fargate.md) | Hosting de la app en ECS Fargate con ALB, RDS y Secrets Manager | Aceptada | 2026-12-05 |

> Las seis primeras decisiones se tomaron antes de crear este registro y se reconstruyeron a
> posteriori; por eso todas llevan la misma fecha. A partir de ahora cada ADR se escribe cuando se
> toma la decisión.
>
> **Nota de numeración:** el ADR-0035 (datos semilla) se creó originalmente como ADR-0015. Se
> renumeró para resolver la colisión con [ADR-0015](0015-endurecimiento-de-la-configuracion-de-arranque.md)
> (endurecimiento de la configuración de arranque).

---

## ✅ Cuándo escribir un ADR

Escribe uno si la decisión cumple **al menos uno** de estos criterios:

- Es **difícil o cara de revertir** (base de datos, contrato de API público, infraestructura).
- Afecta a **más de un módulo** o a backend y frontend a la vez.
- Introduce una **dependencia, herramienta o servicio** nuevo.
- Cambia **contrato de API, modelo de datos, seguridad o despliegue**.
- **Contradice o matiza** una regla de [`AGENTS.md`](../../AGENTS.md) o un ADR anterior.

No escribas un ADR para: nombres de variables, campos de un DTO, estilos, refactors internos sin
cambio de contrato, decisiones ya cubiertas por un ADR vigente. El registro pierde valor si se
llena de ruido.

## 🔄 Ciclo de vida

```
 Propuesta ──► Aceptada ──► Reemplazada por ADR-XXXX
     │
     └────────► Rechazada
```

- **Propuesta:** se está discutiendo; puede cambiar.
- **Aceptada:** se implementó o se va a implementar; es la referencia vigente.
- **Rechazada:** se evaluó y se descartó. Se conserva para no repetir el análisis.
- **Reemplazada por ADR-XXXX:** la decisión cambió. El ADR viejo **no se borra** ni se reescribe:
  se le cambia el estado y se enlaza al nuevo.

### Reglas de inmutabilidad

1. Una vez **Aceptada**, el cuerpo del ADR no se edita. Solo se permiten correcciones tipográficas
   y el cambio de estado.
2. Para cambiar de opinión: **ADR nuevo** que diga `Reemplaza a ADR-000X`, y en el viejo
   `Reemplazada por ADR-000Y`.
3. Un ADR por decisión. Si una decisión depende de otra, se enlazan en vez de fusionarse.

## 🔢 Numeración y nombres

- Cuatro dígitos, empezando en `0001`, consecutivos y **sin reutilizar** números.
- Archivo: `NNNN-titulo-en-kebab-case.md`, en español y sin acentos
  (`0007-cache-de-catalogo.md`).
- El título visible dentro del archivo sí lleva acentos y mayúsculas.

## 🛠 Crear un ADR

```bash
make adr TITLE="Caché de catálogo en Redis"
# → docs/adr/0007-cache-de-catalogo-en-redis.md
```

El comando calcula el siguiente número, genera el slug y copia [`template.md`](template.md).
Después:

1. Rellena contexto, decisión, alternativas y consecuencias.
2. Añade la fila al [índice](#-índice) de este README.
3. Si la decisión reemplaza otra, actualiza el estado del ADR anterior.
4. Revisa el ADR en el mismo PR que el cambio, no en uno posterior.

Sin `make`, se puede copiar `template.md` a mano respetando la numeración.

## 🔗 Relación con el resto de la documentación

| Documento | Qué aporta |
|-----------|-----------|
| [`../architecture.md`](../architecture.md) | Vista resumida; su tabla de decisiones enlaza aquí |
| [`../backend.md`](../backend/README.md), [`../frontend.md`](../frontend/README.md) | Cómo se implementa hoy |
| [`../api-conventions.md`](../backend/api-conventions.md) | Convenciones de API (en errores y paginación manda el código) |
| [`../../AGENTS.md`](../../AGENTS.md) | Reglas de trabajo; obliga a registrar decisiones aquí |

Los ADRs son **permanentes**. Los planes de `docs/plans/` son efímeros: describen un cambio
concreto y pueden quedar obsoletos sin problema.
