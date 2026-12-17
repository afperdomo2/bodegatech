# ADR-0024: Actuator en un puerto de management separado

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0023](0023-imagenes-docker-y-perfil-staging.md) (imágenes y despliegue), [ADR-0005](0005-prefijo-api-explicito-sin-context-path.md) (rutas sin `context-path`)

## Contexto

Actuator se servía en el mismo puerto que la API (`8080`). Solo estaba expuesto `health`, que debe
ser público para el balanceador, así que hoy no había fuga. Pero el siguiente paso de observabilidad
es exponer `/actuator/prometheus`, y la cadena de `SecurityConfig` termina en
`anyRequest().permitAll()`: cualquier endpoint de Actuator que se añada queda accesible desde
internet salvo que se blinde a mano.

El ADR-0023 ya dejó anotado que mover Actuator a un puerto de management separado era una mejora
de hardening pendiente. Además, el despliegue es con contenedores (ECS o Kubernetes), donde
`127.0.0.1` aísla demasiado: un scraper en otro contenedor del mismo pod no alcanzaría el puerto.

## Decisión

«Actuator deja de servirse en el puerto de la API: escucha en `8081` (`MANAGEMENT_PORT`),
bindeado a `127.0.0.1` en local y a `0.0.0.0` dentro del contenedor, sin publicar el puerto.»

Detalle:

- `application.yml` declara `management.server.port` y `management.server.address`; en `:8080` los
  paths `/actuator/**` devuelven **404**.
- El `Dockerfile` fija `MANAGEMENT_ADDRESS=0.0.0.0` para que Prometheus (o cualquier agente del
  mismo pod/VPC) alcance el puerto, y **no se mapea** al host ni se expone en el balanceador.
- El `HEALTHCHECK` de la imagen y los probes de Kubernetes apuntan a `8081`.
- Las operaciones de Actuator en OpenAPI declaran su propio `server` con el puerto de management,
  para que «Try it out» en Swagger no dé 404.
- `scripts/aws-doctor.sh` comprueba el túnel contra `/docs`: el túnel solo expone `8080` y Actuator
  ya no vive ahí.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener `8080` y proteger `prometheus` con `X-Internal-Api-Key` | Cero cambios de puerto | Mezcla el secreto de la Lambda con el monitoreo y cualquier endpoint futuro nace público | La separación de planos es más robusta |
| Mantener `8080` y bloquearlo en el reverse proxy | Patrón habitual | Hoy no hay proxy en el repo; dependería de infraestructura que aún no existe | Se puede añadir después |
| Bindear `127.0.0.1` también en el contenedor | Máximo aislamiento | Un scraper en otro contenedor del pod no lo alcanza | Rompe el objetivo de métricas |
| Puerto de management separado (elegida) | Métricas fuera del puerto público sin depender del proxy | Hay que actualizar healthchecks, e2e, RUNBOOK y Swagger | — |

## Consecuencias

- **Positivas:**
  - `/actuator/prometheus` puede exponerse sin quedar público.
  - El plano de gestión queda separado del de negocio, como en cualquier servicio serio.
  - Los probes siguen siendo públicos dentro de la red del pod.
- **Negativas / deuda asumida:**
  - El health se muda: quien lo consultaba en `:8080` debe usar `:8081` (e2e, RUNBOOK, Makefile,
    healthchecks y pruebas).
  - `EXPOSE 8081` en la imagen es solo documental; si alguien usa `docker run -P`, publicaría el
    puerto. En ECS/Kubernetes no debe mapearse.
  - En local escucha en `127.0.0.1`; para probar desde otro equipo hay que cambiar
    `MANAGEMENT_ADDRESS`.
- **Neutras:**
  - Sin dependencias nuevas: es configuración de Spring Boot.
  - El puerto sigue siendo configurable para no chocar con otro proceso.

## Referencias

- [`Dockerfile`](../../Dockerfile) — `MANAGEMENT_ADDRESS`, `EXPOSE` y `HEALTHCHECK`.
- [`docs/operations/deployment.md`](../operations/deployment.md) — variables, healthchecks y probes.
- [`docs/architecture.md`](../architecture.md) — sección Observabilidad.
- [`../RUNBOOK.md`](../../RUNBOOK.md) — comandos de health en `:8081`.
