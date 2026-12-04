# ADR-0030: Receptor de alertas local con Mailpit e inhibiciones

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0029](0029-alertas-de-sintomas-y-sonda-externa-diferida.md) (alertas), [ADR-0026](0026-stack-local-de-observabilidad-con-prometheus-alertmanager-y-grafana.md) (stack local)

## Contexto

Alertmanager solo entregaba las alertas al `alert-sink`, un webhook que imprime JSON en un log.
Para ver una alerta había que abrir Alertmanager o mirar `make obs-logs`; no había una entrega
parecida a la de producción (email/Slack) y nadie recibía nada si no estaba mirando.

Además, cuando `BackendDown` se dispara, en el mismo minuto lo hacen `HighLatency`,
`HighErrorRate`, `TomcatThreadsHigh` e `ImagesProcessingStuck`: cuatro síntomas del mismo
problema que generan ruido y correos duplicados.

Restricciones:

- En local no hay SMTP real ni webhook de Slack, y no se quieren secretos en el repo.
- El camino de entrega debe ser real y verificable, no solo una maqueta.
- La configuración debe ser la misma que se usará en producción cambiando solo el destino.

## Decisión

«Añadimos Mailpit al Compose local y Alertmanager entrega cada alerta a dos receptores: email
(SMTP de Mailpit) y webhook (sink). Añadimos una regla de inhibición para que `BackendDown`
silencie los síntomas derivados.»

Detalle:

- Mailpit `v1.34.1` escucha SMTP en `1025` y UI en `8025` (solo loopback).
- Receptor `dev-alerts` con `email_configs` (smarthost `mailpit:1025`, `require_tls: false`) y
  `webhook_configs` (`alert-sink`).
- En producción se cambia el `smarthost` por el SMTP real o se añade `slack_configs`; la ruta y
  la inhibición se mantienen.
- `inhibit_rules`: `BackendDown` inhibe `HighLatency`, `HighErrorRate`, `TomcatThreadsHigh` e
  `ImagesProcessingStuck` con el mismo `job`.
- Las agregaciones de `HighErrorRate` y `HighLatency` conservan `job` (`sum by (job)`,
  `sum by (le, job)`) para que la inhibición pueda emparejar.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Configurar ya el SMTP/Slack real | Entrega definitiva | Requiere credenciales y un proveedor; no verificable en local | Se hará al desplegar |
| MailHog en vez de Mailpit | Muy conocido | Proyecto menos activo; Mailpit es su sucesor | Mailpit está mantenido |
| Grafana Alerting | Todo en Grafana | Reglas y contactos menos portables; duplica el motor | Prometheus + Alertmanager ya existe |
| No inhibir | Menos configuración | Tormenta de alertas con una sola causa | El ruido hace ignorar las alertas |
| Inhibir por `equal: [instance]` | Más específico | `HighLatency`/`HighErrorRate` no conservan `instance` tras agregar | `job` es suficiente con un backend |

## Consecuencias

- **Positivas:**
  - Se ve la alerta como un email real en la UI de Mailpit, sin configurar SMTP externo.
  - El mismo receptor se promueve a producción cambiando el `smarthost`.
  - `BackendDown` deja de arrastrar cuatro alertas derivadas.
- **Negativas / deuda asumida:**
  - Mailpit no tiene TLS ni autenticación: es solo para local.
  - Las alertas inhibidas siguen visibles en Alertmanager como `suppressed`; no se borran.
  - El email usa la plantilla por defecto de Alertmanager; personalizarla es trabajo aparte.
  - Si se añade Slack, hay que gestionar el secreto del webhook.
- **Neutras:**
  - Un contenedor más (~20 MB) en el stack local.
  - Sin cambios en el backend ni en las métricas.

## Referencias

- [`observability/alertmanager/alertmanager.yml`](../../observability/alertmanager/alertmanager.yml) — receptores e inhibiciones.
- [`observability/compose.yml`](../../observability/compose.yml) — Mailpit.
- [`observability/README.md`](../../observability/README.md) — URLs y cómo cambiar el receptor.
- [`RUNBOOK.md`](../../RUNBOOK.md#alertas) — dónde ver la alerta.
