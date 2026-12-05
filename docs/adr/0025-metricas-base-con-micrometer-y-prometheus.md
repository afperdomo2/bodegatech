# ADR-0025: Métricas base con Micrometer y Prometheus

- **Estado:** Aceptada
- **Fecha:** 2026-12-03
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0024](0024-actuator-en-un-puerto-de-management-separado.md) (puerto de management), [ADR-0022](0022-alertas-de-cloudwatch-con-sns-y-umbrales-por-evento.md) (alertas de la Lambda)

## Contexto

El backend solo exponía `health`. No había forma de responder preguntas básicas de operación:
cuántas peticiones fallan, cuánto tardan, si el pool de PostgreSQL se agota o si el heap se llena.
Los límites conocidos eran un monolito Spring Boot, un único PostgreSQL y un despliegue en
contenedores (ECS/Kubernetes) donde el plano de gestión ya está aislado en `:8081` (ADR-0024).

También había que evitar dos errores comunes en proyectos pequeños: montar una plataforma de
observabilidad completa antes de tener señales, y publicar métricas por el puerto de la API.

## Decisión

«Añadimos `micrometer-registry-prometheus` y exponemos `GET /actuator/prometheus` en el puerto de
management (`:8081`). Prometheus hará *pull* cuando se despliegue el stack; la aplicación solo
publica el texto.»

Detalle:

- Métricas automáticas: HTTP (`http_server_requests_seconds_*`), Hikari, JVM, Tomcat y eventos de
  Logback. Sin código.
- Tag común `application="bodegatech"` para distinguir la app si comparte Prometheus.
- Latencia con buckets SLO explícitos (`50ms…5s`) en vez de los buckets por defecto, para que
  `histogram_quantile` dé un p95 útil sin multiplicar series.
- El endpoint vive solo en `:8081`; en `:8080` devuelve 404. No se publica el puerto.
- Los contadores de negocio se añaden después, con etiquetas de baja cardinalidad.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| OTLP push a un Collector (starter de OpenTelemetry) | Un solo pipeline con trazas futuras | Requiere Collector desde el día uno | Se adoptará al añadir trazas; para métricas, pull es más simple |
| `/actuator/metrics` solo (JSON) | Cero dependencias | No es un formato de scrape; no hay histórico ni alertas | No resuelve el problema |
| StatsD o Graphite | Push simple | Otro agente, otro formato y menos ecosistema para Grafana | Prometheus es el estándar con Grafana |
| Publicar en `:8080` | Sin paso 6 | Métricas accesibles desde internet | Descartado por seguridad (ADR-0024) |
| Percentiles calculados en la app | No necesita histogramas | No se pueden agregar entre instancias y pierden precisión | Los histogramas SLO son agregables |

## Consecuencias

- **Positivas:**
  - Latencia, errores, pool de BD, heap y GC disponibles sin escribir código.
  - El formato es estable y compatible con Prometheus/Grafana.
  - La cardinalidad queda acotada por el uso de plantillas de ruta y buckets explícitos.
- **Negativas / deuda asumida:**
  - Una dependencia nueva y un endpoint más que mantener.
  - `uri="UNKNOWN"` agrupa las peticiones que no llegan a MVC (401, 404 de Security): es esperado,
    pero limita el detalle de esos casos.
  - El scrape, la retención y los dashboards no están aquí: son el siguiente paso.
  - `jvm_memory_max_bytes` puede ser `-1` en pools sin límite; los dashboards deben filtrarlo.
- **Neutras:**
  - Sin impacto medible en rendimiento para este volumen.
  - Sin autenticación en `:8081`: la seguridad es de red (loopback o puerto no publicado).

## Referencias

- [`build.gradle`](../../build.gradle) — dependencia del registro.
- [`application.yml`](../../src/main/resources/application.yml) — exposición, tag y SLOs.
- [`docs/architecture.md`](../architecture.md) — sección Observabilidad.
- [`docs/operations/deployment.md`](../operations/deployment.md) — endpoint y ejemplo de scrape.
