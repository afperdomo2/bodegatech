# ADR-0026: Stack local de observabilidad con Prometheus, Alertmanager y Grafana

- **Estado:** Aceptada
- **Fecha:** 2026-12-03
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0024](0024-actuator-en-un-puerto-de-management-separado.md) (puerto de management), [ADR-0025](0025-metricas-base-con-micrometer-y-prometheus.md) (métricas de la app)

## Contexto

Desde el ADR-0025 el backend publica métricas en `:8081/actuator/prometheus`, pero no había nada
que las recolectara ni nadie a quien avisar. Para el desarrollo hacía falta un stack que permitiera
ver latencia, errores y pool de conexiones, y probar una alerta de punta a punta sin depender de
un proveedor externo ni de credenciales SMTP.

Restricciones:

- Es un entorno **local**; no hay que operarlo en producción todavía.
- La app debe seguir arrancando sin observabilidad: es una herramienta, no una dependencia.
- `make reset` borra el volumen de PostgreSQL; no debe arrastrar el histórico de métricas.
- El backend corre en el host (no en un contenedor), así que un scraper en Docker necesita
  `host.docker.internal` y que Actuator escuche en `0.0.0.0`.

## Decisión

«La observabilidad local vive en `observability/`, un proyecto de Compose **independiente**, con
Prometheus, Alertmanager y Grafana; Prometheus hace *pull* de `:8081`, Alertmanager envía a un
sink webhook y Grafana se provisiona con datasource y dashboard.»

Detalle:

- Versiones fijadas: Prometheus `v3.16.0`, Alertmanager `v0.35.1`, Grafana `13.3.2` y Python
  `3.13-alpine` para el sink.
- Puertos publicados solo en `127.0.0.1`: `9090`, `9093` y `3000`.
- `extra_hosts: host.docker.internal:host-gateway` para alcanzar el host en Linux.
- Regla `BackendDown` (`up{job="bodegatech"} == 0`, `for: 1m` en local) y sink que imprime el
  webhook con `make obs-logs`.
- Dashboard de seis paneles provisionado desde JSON; no se edita en la UI.
- Grafana `admin/admin` por defecto, configurable por entorno.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Grafana Cloud | Cero infraestructura local y alertas reales | Datos fuera de la máquina y límites de plan | Buena opción futura; para aprender el pipeline local no sirve igual |
| Un solo `compose.dev.yml` con perfiles | Un archivo menos | `down -v` pone en riesgo el histórico y `make up` crece | Se prefiere separar ciclo de vida y volúmenes |
| Solo Grafana Alerting (sin Alertmanager) | Un contenedor menos | Provisionar reglas y contactos en Grafana es más frágil; las reglas no son portables | Alertmanager es el estándar y el paso 11 solo cambia el receptor |
| ELK/OpenSearch | Búsqueda potente | 2-4 GB de RAM para un CRUD pequeño | Sobredimensionado |
| Solo Prometheus UI | Cero Grafana | Sin dashboards ni vista de negocio | El objetivo es aprender a mirar, no solo recolectar |

## Consecuencias

- **Positivas:**
  - Se ve el efecto de las métricas y se prueba una alerta real sin tocar producción.
  - La app y la observabilidad se levantan y se destruyen por separado.
  - Las reglas y el dashboard están versionados y se revisan en PR.
- **Negativas / deuda asumida:**
  - Tres contenedores y ~1 GB de RAM mientras está encendido; no se deja siempre arriba.
  - Para scrapear hay que arrancar el backend con `MANAGEMENT_ADDRESS=0.0.0.0`, lo que expone
    `:8081` en la red local durante la prueba.
  - Prometheus vive en la misma máquina: si la máquina cae, `up == 0` no se evalúa. El prober
    externo / dead-man's switch queda pendiente.
  - Sin TLS ni usuarios reales; versiones fijadas que habrá que actualizar a mano.
- **Neutras:**
  - El sink se sustituye por email/Slack en el paso de alertas definitivas.
  - La retención es de 15 días; el histórico vive en un volumen nombrado.

## Referencias

- [`observability/README.md`](../../observability/README.md) — arranque y límites.
- [`observability/compose.yml`](../../observability/compose.yml) — servicios y versiones.
- [`docs/operations/deployment.md`](../operations/deployment.md) — sección de observabilidad local.
- [`RUNBOOK.md`](../../RUNBOOK.md) — diagnóstico de «target down» y «no llega la alerta».
