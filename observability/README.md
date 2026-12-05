# Observabilidad local

Stack de desarrollo para ver métricas y logs del backend y probar una alerta. Es un proyecto de
Compose **separado** del de la aplicación: `make up` sigue levantando solo PostgreSQL y
`make reset` no borra este histórico.

```
Métricas
  Backend :8081/actuator/prometheus
          ▲ scrape 15 s
     Prometheus :9090 ──► reglas ──► Alertmanager :9093 ──► Mailpit (email)
                                                          └──► alert-sink (logs)

Logs
  Backend ──► logs/bodegatech.json ──► Alloy ──► Loki :3100

Consulta
  Grafana :3000 ──► Prometheus (PromQL) y Loki (LogQL)
```

## Arranque

El backend debe escuchar Actuator en `0.0.0.0` para que el contenedor lo alcance:

```bash
# Terminal A: backend con Actuator accesible desde Docker
# y logs JSON en logs/bodegatech.json
make backend-obs

# Terminal B: stack de observabilidad
make obs-up
```

Espera ~30 s y abre:

| Servicio | URL | Credenciales |
|---|---|---|
| Grafana | <http://localhost:3000> | las que configures (`GRAFANA_ADMIN_PASSWORD`) |
| Prometheus | <http://localhost:9090> | — |
| Alertmanager | <http://localhost:9093> | — |
| Loki | <http://localhost:3100> | — |
| Alloy (UI) | <http://localhost:12345> | — |
| Mailpit (email) | <http://localhost:8025> | — |

El dashboard **BodegaTech — Backend** (carpeta *BodegaTech*) trae: estado del backend, tasa de
5xx, heap, peticiones por estado, latencia p95, pool de Hikari, movimientos por tipo, stock bajo,
imágenes en `PROCESSING` y los errores/avisos recientes desde Loki.

## De dónde salen los logs

En `dev`, logback escribe **dos** salidas del mismo evento:

- consola con color (lo que ves en la terminal);
- `logs/bodegatech.json`, una línea JSON por evento, con `requestId` incluido.

Alloy monta `../logs` en `/var/log/bodegatech` y empuja el archivo a Loki. Por eso `make obs-up`
crea `logs/` antes de arrancar: si lo creara Docker, quedaría como root y el backend no podría
escribir.

En `staging`/`prod` no hay archivo: el log JSON sale por stdout y lo captura el runtime del
contenedor.

## Consultar logs en Grafana

Explora → datasource **Loki**:

```logql
{app="bodegatech"} |= "8f3c1a"                    # todo lo de una petición
{app="bodegatech"} | json | level="ERROR"         # solo errores
{app="bodegatech"} | json | logger_name=~"Product.*"
```

También puedes probarlo contra la API de Loki:

```bash
curl -s --get --data-urlencode 'query={app="bodegatech"} |= "prueba-logs"' \
  'http://localhost:3100/loki/api/v1/query_range' | jq '.data.result[].values'
```

## Alertas

Prometheus evalúa estas reglas (`prometheus/alerts.yml`) y las envía a Alertmanager:

| Alerta | Condición | `for` |
|---|---|---|
| `BackendDown` | `up == 0` | 1m |
| `HighErrorRate` | más del 5 % de 5xx, con tráfico mínimo | 5m |
| `HighLatency` | p95 > 500 ms | 10m |
| `DbPoolExhausted` | conexiones pendientes > 0 | 2m |
| `JvmHeapHigh` | heap > 90 % del máximo | 10m |
| `TomcatThreadsHigh` | hilos de Tomcat > 90 % | 5m |
| `ImagesProcessingStuck` | imágenes en `PROCESSING` > 0 | 10m |

Las de Tomcat necesitan `server.tomcat.mbeanregistry.enabled: true` (ya está en
`application.yml`); sin ello Micrometer solo publica sesiones.

```bash
make obs-test-rules     # promtool: sintaxis + casos con series inventadas
```

Para verlas:

- **Mailpit:** <http://localhost:8025> (buzón SMTP de desarrollo; cada alerta llega como email).
- **Alertmanager:** <http://localhost:9093> (activas, silencios, historial).
- **Sink de pruebas:** `make obs-logs` imprime el webhook recibido.
- **Prometheus:** <http://localhost:9090/alerts>.

En local cada alerta se entrega a **dos receptores**: email (Mailpit) y webhook (sink). En
producción se sustituye el `smarthost` por el SMTP real o se añade Slack; el sink desaparece.
La sonda externa (host caído) se decide al desplegar; ver ADR-0029.

### Inhibiciones

Si `BackendDown` está activo, Alertmanager silencia `HighLatency`, `HighErrorRate`,
`TomcatThreadsHigh` e `ImagesProcessingStuck`: son síntomas del mismo problema. Se configura en
`inhibit_rules` y evita la tormenta de alertas.

### Generar un 500 de prueba

En `dev` existe `GET /demo/error`, que lanza una excepción controlada para ver la tasa de 5xx
sin romper nada:

```bash
make demo-errors      # 60 peticiones a /demo/error
# espera ~20 s al siguiente scrape
```

El panel **Tasa de 5xx** pasa a 100 %. Para que dispare `HighErrorRate` hay que mantener el
tráfico 5 minutos (la regla exige 5 % durante 5m). El endpoint solo existe con el perfil `dev`.

## Comprobar que scrapea y recibe logs

```bash
# métricas
curl -s localhost:9090/api/v1/targets | jq '.data.activeTargets[].health'   # "up"

# Loki listo
curl -s localhost:3100/ready

# una petición con id propio
curl -s -o /dev/null -H 'X-Request-Id: prueba-logs' http://localhost:8080/api/products
make logs-backend      # o tail -f logs/bodegatech.json
```

Si el target sale `down`, el backend arrancó con `127.0.0.1`: usa `make backend-obs`.

## Comandos

```bash
make obs-up        # levanta Prometheus, Alertmanager, Loki, Alloy y Grafana
make obs-down      # los detiene (conserva datos)
make obs-logs      # sigue los logs de todos los servicios
make obs-reset     # borra contenedores y volúmenes (pierde el histórico)
make logs-backend  # sigue el JSON del backend (dev)
```

## Versiones de los plugins de Grafana

Grafana 13 sirve los datasources (Loki, Prometheus, MySQL…) como plugins que descarga o actualiza
al arrancar. `preinstall_auto_update` viene activo, así que un stack parado unos días puede
actualizar Loki en el primer `make obs-up` (pasó con 13.2.5 → 13.2.6 el 2026-12-04).

Síntoma: una pestaña abierta con el bundle anterior falla al abrir el editor de Loki con
`ChunkLoadError: Loading chunk 952 failed` (`loki-query-field.js`). Loki y la consulta funcionan;
lo que no carga es el JS del editor.

`compose.yml` fija la versión y corta las actualizaciones:

| Ajuste | Efecto |
|---|---|
| `GF_PLUGINS_PREINSTALL_SYNC=loki@13.2.6` | Instala esa versión de Loki antes de abrir el puerto |
| `GF_PLUGINS_PREINSTALL_AUTO_UPDATE=false` | El resto se queda en la versión empaquetada en la imagen |

Si el error reaparece (por ejemplo tras subir la versión fijada), recarga forzada con
`Ctrl+Shift+R` y cierra las demás pestañas de Grafana. Los assets del plugin se sirven con
`Cache-Control: max-age=3600`, así que un F5 normal puede seguir usando el bundle viejo.

Para subir la versión fijada: cambia el valor en `compose.yml`, `make obs-down && make obs-up` y
recarga con `Ctrl+Shift+R`.

## Límites conocidos

- **Es solo para local.** Versiones fijadas en `compose.yml`; sin TLS ni usuarios reales.
- **Plugins de Grafana:** Loki se fija a `13.2.6` y las actualizaciones automáticas están apagadas
  (`GF_PLUGINS_*`). Ver [Versiones de los plugins de Grafana](#versiones-de-los-plugins-de-grafana).
- **Prometheus vive en la misma máquina que el backend.** Si se cae la máquina entera, `up == 0`
  no se evalúa y nadie avisa. El prober externo queda pendiente.
- **El puerto 8081 se expone en el host** con `MANAGEMENT_ADDRESS=0.0.0.0` mientras dure la
  prueba. Vuelve a `make backend` (127.0.0.1) al terminar.
- **Logs:** 7 días de retención en Loki y ~100 MB de archivo local. No es un archivo de auditoría.
- **PII:** no se registran cuerpos, cabeceras sensibles ni emails. El `requestId` es una etiqueta
  de diagnóstico, no un dato personal.
