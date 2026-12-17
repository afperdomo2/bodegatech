# ADR-0005: Prefijo `/api/**` explícito por controlador, sin `context-path`

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [`../architecture.md`](../architecture.md), [`../api-conventions.md`](../backend/api-conventions.md)

## Contexto

La aplicación expone tres superficies HTTP con propósitos distintos:

- la API de negocio, consumida por la SPA;
- Actuator (`/actuator/health`, métricas), consumido por operación y CI;
- Swagger UI / OpenAPI, para documentación.

Había que decidir cómo separar la API del resto sin mover Actuator ni Swagger.

## Decisión

«No usamos `server.servlet.context-path`. Cada controlador declara su ruta completa empezando por
`/api/...` en su `@RequestMapping`. Actuator y Swagger quedan en la raíz.»

Ejemplos: `@RequestMapping("/api/products")`, `@RequestMapping("/api/products/{productId}/images")`,
`@RequestMapping("/api/product-images")`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| `server.servlet.context-path: /api` | Prefijo centralizado; imposible olvidarlo | Mueve **también** Actuator y Swagger, salvo configurar `management.server.base-path` y rutas extra | Complejidad de configuración y URLs menos predecibles |
| Sin prefijo (`/products`) | Rutas cortas | Colisiona con estáticos, Actuator y documentación | Ambigüedad a futuro |
| Prefijo en un reverse proxy | El backend no se preocupa | Depende del entorno; en local no existe | El contrato cambiaría entre entornos |
| Prefijo explícito por controlador (elegida) | Actuator/Swagger estables, rutas explícitas y grepables | Se puede olvidar el prefijo en un controlador nuevo | — |

## Consecuencias

- **Positivas:** `/actuator/**` y Swagger no cambian al versionar la API; cada controlador es
  autocontenido; el frontend y los tests de contrato usan rutas absolutas claras.
- **Negativas / deuda asumida:**
  - **No hay enforcement central**: un controlador nuevo sin `/api/` responde en la raíz y pasa los
    tests si estos usan la misma ruta errónea. Revisarlo en code review.
  - Un futuro versionado (`/api/v2`) obliga a tocar cada controlador o a introducir un prefijo
    común entonces.
- **Neutras:** el prefijo forma parte del contrato público; cambiarlo es un breaking change.

## Referencias

- [`../api-conventions.md`](../backend/api-conventions.md)
- [`AGENTS.md` → Trampa 12](../../AGENTS.md)
