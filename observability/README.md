# Observabilidad local

Stack de desarrollo para ver métricas y logs del backend y probar una alerta. Es un proyecto de
Compose **separado** del de la aplicación: `make up` sigue levantando solo PostgreSQL y
`make reset` no borra este histórico.

```
Métricas
  Backend :8081/actuator/prometheus
          ▲ scrape 15 s
     Prometheus :9090 ──► reglas ──► Alertmanager :9093 ──► alert-sink (logs)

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

El dashboard **BodegaTech — Backend** (carpeta *BodegaTech*) trae: estado del backend, tasa de
5xx, heap, peticiones por estado, latencia p95, pool de Hikari y los errores/avisos recientes
desde Loki.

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

## Límites conocidos

- **Es solo para local.** Versiones fijadas en `compose.yml`; sin TLS ni usuarios reales.
- **Prometheus vive en la misma máquina que el backend.** Si se cae la máquina entera, `up == 0`
  no se evalúa y nadie avisa. El prober externo queda pendiente.
- **El puerto 8081 se expone en el host** con `MANAGEMENT_ADDRESS=0.0.0.0` mientras dure la
  prueba. Vuelve a `make backend` (127.0.0.1) al terminar.
- **Logs:** 7 días de retención en Loki y ~100 MB de archivo local. No es un archivo de auditoría.
- **PII:** no se registran cuerpos, cabeceras sensibles ni emails. El `requestId` es una etiqueta
  de diagnóstico, no un dato personal.
