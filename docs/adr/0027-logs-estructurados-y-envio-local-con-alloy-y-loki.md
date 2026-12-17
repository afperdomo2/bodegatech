# ADR-0027: Logs estructurados y envío local con Alloy y Loki

- **Estado:** Aceptada
- **Fecha:** 2026-12-03
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0026](0026-stack-local-de-observabilidad-con-prometheus-alertmanager-y-grafana.md) (stack local), [ADR-0024](0024-actuator-en-un-puerto-de-management-separado.md) (correlación en logs)

## Contexto

Los logs del backend eran texto plano en consola. El `requestId` (ADR-0024) permitía correlacionar
líneas, pero no había forma de buscarlas por fecha, nivel o petición: `grep` sobre un archivo no
cruza con métricas ni sobrevive a un reinicio del terminal.

En local el backend se ejecuta con `bootRun` en el **host**, no en un contenedor, mientras que el
stack de observabilidad sí está en Docker. Un agente como Alloy no puede leer el stdout de otro
proceso del host; necesita una fuente: archivo, journald o el stdout de un contenedor.

En `staging`/`prod` el artefacto corre en un contenedor y su stdout ya lo captura el runtime.

## Decisión

«En `staging`/`prod` el log sale en JSON (`logstash`) por stdout. En `dev` la consola mantiene el
patrón legible con color y, además, logback escribe `logs/bodegatech.json`; Alloy lee ese archivo y
lo envía a Loki con las etiquetas `app`, `env` y `job`.»

Detalle:

- El encoder estructurado se declara en `logback-spring.xml` (`StructuredLogEncoder`), porque la
  configuración de logback es propia y `logging.structured.format.console` no basta.
- Archivo de dev: rotación de 10 MB, 7 días y ~100 MB de tope; `logs/` está en `.gitignore`.
- Loki guarda 7 días (`retention_period: 168h`, compactor). No es un almacén de auditoría.
- Etiquetas de Loki: solo `app`, `env` y `job`. `requestId`, `level` y `logger_name` se extraen al
  consultar con `| json`; una etiqueta por id explotaría la cardinalidad.
- `make obs-up` crea `logs/` antes de levantar Alloy para que el directorio pertenezca al usuario
  y no a root (Docker lo crearía como root si faltara).
- No se registran cuerpos de petición, cabeceras sensibles ni emails.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| `loki.source.docker` leyendo stdout del backend | Sin archivo intermedio | Obliga a correr el backend en Docker también en dev | Cambia el flujo de desarrollo actual |
| Appender OTel de Logback (OTLP) | Un solo pipeline con trazas futuras | Otra dependencia y Collector | Se valorará al añadir trazas |
| `grep` + archivos rotados | Cero infraestructura | Sin búsqueda por tiempo, nivel ni correlación con métricas | Es el problema actual |
| ELK/OpenSearch | Búsqueda potente | 2-4 GB de RAM para un CRUD pequeño | Sobredimensionado |
| Logs solo en CloudWatch en local | Sin stack local | Requiere AWS y credenciales para desarrollo | Peor experiencia local |

## Consecuencias

- **Positivas:**
  - Se busca una petición completa por `requestId` y se cruza con la ventana de métricas.
  - El mismo formato JSON sirve para el contenedor en producción.
  - La rotación evita que el archivo de dev crezca sin control.
- **Negativas / deuda asumida:**
  - En dev se escribe un archivo adicional (doble salida del mismo evento).
  - El mecanismo de envío difiere entre local (archivo) y producción (stdout del contenedor).
  - Loki retiene 7 días: no sirve para auditoría ni para investigar incidentes antiguos.
  - El archivo de dev no se versiona; si se borra, se pierde el histórico local.
- **Neutras:**
  - Sin impacto en los tests: el appender de archivo vive solo en `dev`.
  - El panel de logs del dashboard usa el datasource Loki; si Loki está caído, ese panel queda vacío.

## Referencias

- [`logback-spring.xml`](../../src/main/resources/logback-spring.xml) — appenders y encoder.
- [`observability/alloy/config.alloy`](../../observability/alloy/config.alloy) — envío a Loki.
- [`observability/loki/loki-config.yml`](../../observability/loki/loki-config.yml) — retención.
- [`observability/README.md`](../../observability/README.md) — consultas y comandos.
