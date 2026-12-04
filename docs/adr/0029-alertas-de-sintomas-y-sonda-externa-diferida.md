# ADR-0029: Alertas de síntomas y sonda externa diferida

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0025](0025-metricas-base-con-micrometer-y-prometheus.md) (métricas), [ADR-0026](0026-stack-local-de-observabilidad-con-prometheus-alertmanager-y-grafana.md) (stack local)

## Contexto

El stack local ya mostraba latencia, 5xx, Hikari y heap en Grafana, pero solo existía una regla
de alerta: `BackendDown` (`up == 0`). Un panel no avisa: si nadie lo mira, una degradación pasa
desapercibida.

Además, `up == 0` lo evalúa Prometheus en la **misma máquina** que el backend. Si se cae el host
entero, Prometheus muere con él y nadie evalúa la regla.

Restricciones:

- Es un proyecto pequeño: las alertas deben ser pocas, accionables y con poco ruido.
- En local no hay SMTP ni Slack configurados; el receptor es el `alert-sink` webhook.
- Todavía no hay despliegue real ni infraestructura AWS del backend.

## Decisión

«Añadimos cinco alertas de síntomas en Prometheus (5xx, p95, pool, heap e hilos), con pruebas de
reglas con `promtool`. La sonda externa se aplaza al despliegue: en AWS se usará el health del
ALB o Route 53 con alarma de CloudWatch; en un VPS, un servicio de uptime externo.»

Detalle:

- Reglas: `HighErrorRate` (5 % de 5xx, 5m), `HighLatency` (p95 > 500 ms, 10m),
  `DbPoolExhausted` (pending > 0, 2m), `JvmHeapHigh` (90 %, 10m) y `TomcatThreadsHigh` (90 %, 5m).
- `HighErrorRate` exige tráfico mínimo (`> 0.1 req/s`) para no dispararse con el denominador en cero.
- Los hilos de Tomcat requieren `server.tomcat.mbeanregistry.enabled: true`; sin los MBeans,
  Micrometer solo publica sesiones.
- Las reglas se prueban con `make obs-test-rules` (`promtool`, series inventadas, sin backend).
- En local el receptor sigue siendo el sink; cambiarlo a email/Slack es una edición de
  `alertmanager.yml`, sin código.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Sonda externa SaaS ahora | Cubre la caída del host desde el día uno | Cuenta externa y datos fuera; en local no aporta | Se implementará al desplegar |
| blackbox_exporter en el mismo host | Todo Prometheus, sin SaaS | Muere con la máquina: no cubre el caso | No resuelve el agujero |
| Grafana Alerting en vez de Prometheus | Todo en una UI | Reglas menos portables y más frágiles de provisionar | Prometheus + Alertmanager ya está montado |
| Una alerta por endpoint | Máximo detalle | Ruido y cardinalidad | Las agregadas son suficientes |
| No añadir alertas | Cero mantenimiento | Los paneles exigen que alguien mire | Es el problema actual |

## Consecuencias

- **Positivas:**
  - Las degradaciones avisan sin depender de que alguien abra Grafana.
  - Las reglas están versionadas y probadas en CI/local con `promtool`.
  - El camino de notificación ya existe: Prometheus → Alertmanager → receptor.
- **Negativas / deuda asumida:**
  - Los umbrales son una primera estimación; habrá que calibrarlos con datos reales.
  - Sin sonda externa, una caída total de la máquina sigue siendo invisible hasta el despliegue.
  - En AWS, el health del ALB/Route 53 + CloudWatch será la señal de disponibilidad; no se
    reemplaza Prometheus/Grafana para métricas de aplicación.
  - El receptor local es el sink: no llega email ni Slack hasta configurarlo.
- **Neutras:**
  - Sin dependencias nuevas en el backend.
  - Añadir inhibiciones (por ejemplo, silenciar `HighLatency` cuando `BackendDown` está activo)
    queda como mejora futura de Alertmanager.

## Referencias

- [`observability/prometheus/alerts.yml`](../../observability/prometheus/alerts.yml) — reglas.
- [`observability/prometheus/tests.yml`](../../observability/prometheus/tests.yml) — pruebas.
- [`RUNBOOK.md`](../../RUNBOOK.md#alertas) — qué mirar con cada alerta.
- [`observability/README.md`](../../observability/README.md) — cómo probarlas.
