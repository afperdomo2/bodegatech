# Observabilidad local

Stack de desarrollo para ver las métricas del backend y probar una alerta. Es un proyecto de
Compose **separado** del de la aplicación: `make up` sigue levantando solo PostgreSQL y
`make reset` no borra este histórico.

```
Backend :8081/actuator/prometheus
        ▲ scrape cada 15 s
   Prometheus :9090 ──► reglas ──► Alertmanager :9093 ──► alert-sink (logs)
        ▲
   Grafana :3000
```

## Arranque

El backend debe escuchar Actuator en `0.0.0.0` para que el contenedor lo alcance:

```bash
# Terminal A: backend con el puerto de management accesible desde Docker
make backend-obs

# Terminal B: stack de observabilidad
make obs-up
```

Espera ~30 s y abre:

| Servicio | URL | Credenciales |
|---|---|---|
| Grafana | <http://localhost:3000> | `admin` / `admin` |
| Prometheus | <http://localhost:9090> | — |
| Alertmanager | <http://localhost:9093> | — |

El dashboard **BodegaTech — Backend** (carpeta *BodegaTech*) trae: estado del backend, tasa de
5xx, heap, peticiones por estado, latencia p95 y pool de Hikari.

## Comprobar que scrapea

```bash
curl -s localhost:9090/api/v1/targets | jq '.data.activeTargets[].health'
# "up"
```

Si sale `"down"`:

1. ¿Arrancaste con `make backend-obs`? Con `127.0.0.1` el contenedor no llega.
2. ¿El puerto 8081 responde en el host? `curl -s localhost:8081/actuator/health`.
3. En Linux, `host.docker.internal` lo resuelve `extra_hosts: host-gateway` (ya configurado).

## Probar la alerta

```bash
# para el backend (Ctrl+C en la terminal A) y espera ~1 minuto
curl -s localhost:9093/api/v2/alerts | jq '.[].labels.alertname'
# "BackendDown"

make obs-logs      # el alert-sink imprime el webhook recibido
```

El `for` está en 1 minuto para poder probarlo; en un servidor real serían 2.

## Comandos

```bash
make obs-up      # levanta Prometheus, Alertmanager, Grafana y el sink
make obs-down    # los detiene (conserva datos)
make obs-logs    # sigue los logs de todos los servicios
make obs-reset   # borra contenedores y volúmenes (pierde el histórico)
```

## Límites conocidos

- **Es solo para local.** Las versiones están fijadas en `compose.yml`; no hay TLS ni usuarios
  reales. Grafana usa `admin/admin` por defecto (`GRAFANA_ADMIN_PASSWORD` lo cambia).
- **Prometheus vive en la misma máquina que el backend.** Si se cae la máquina entera, el
  `up == 0` no se evalúa y nadie avisa. El prober externo / dead-man's switch queda pendiente.
- **El puerto 8081 se expone en el host** con `MANAGEMENT_ADDRESS=0.0.0.0` mientras dure la
  prueba. Vuelve a `make backend` (127.0.0.1) al terminar.
- **Sin retención larga:** 15 días de métricas; el histórico vive en el volumen `prometheus_data`.
