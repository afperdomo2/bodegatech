# ADR-0017: Publicación de cobertura en Codecov con OIDC

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0006 (Testcontainers), ADR-0008 (flujo de ramas), ADR-0009 (releases)

## Contexto

El proyecto ya calcula cobertura en las dos capas: JaCoCo en el backend (XML + HTML) y
`@vitest/coverage-v8` en el frontend (umbral 85/75). Hasta ahora el resultado solo queda como
artefacto del run de CI, sin una URL estable que un badge del README pueda leer, y el README
declara cifras que se desactualizan con cada PR.

Se quieren badges de CI, cobertura y licencia sin añadir secretos que rotar ni pasos manuales en
cada release. El repositorio es público, el CI es GitHub Actions y cada workflow sube su parte de
la cobertura (los workflows de backend y frontend tienen filtros de rutas distintos).

## Decisión

«Publicamos la cobertura de backend y frontend en Codecov, con un flag por capa, autenticando los
uploads con OIDC de GitHub Actions en lugar de un `CODECOV_TOKEN`.»

- `codecov/codecov-action@v7` con `use_oidc: true` y `permissions: id-token: write`.
- Flags `backend` (`jacocoTestReport.xml`) y `frontend` (`coverage/bodegatech-ui/lcov.info`), con
  `carryforward: true` para que un commit que solo toca una capa conserve la cobertura de la otra.
- `codecov.yml` en la raíz con target de proyecto 85% (umbral 1%), patch informativo y sin
  comentario automático en PRs.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Badge estático de shields.io con el porcentaje | Cero dependencias y cero configuración | Se desactualiza con cada PR y duplica las cifras de `docs/backend/testing.md` | Un badge que miente es peor que no tenerlo |
| Codecov con `CODECOV_TOKEN` | Funciona también fuera de GitHub Actions | Secreto permanente que hay que crear y rotar | OIDC ya cubre el caso de uso sin secretos |
| Endpoint propio + gist reescrito por el CI | Sin servicio de terceros para el badge | Requiere `GIST_TOKEN` y un paso que reescribe un gist | Más frágil para el mismo resultado |
| Cobertura solo como artefacto del run | Sin dependencias | Sin URL estable; el badge no es posible | No resuelve el objetivo |

## Consecuencias

- **Positivas:**
  - Badge de cobertura real por capa, actualizado en cada push, sin secretos en el repo.
  - El token OIDC caduca en minutos y no se puede reutilizar fuera del run.
  - Codecov es gratuito para repositorios públicos.
- **Negativas / deuda asumida:**
  - Dependencia de un servicio externo (Codecov) y de su GitHub App instalada con acceso al repo.
  - El badge de cobertura muestra la rama por defecto (`main`), así que no refleja `develop` hasta
    que se mergea.
  - `fail_ci_if_error: false`: si el upload falla, el CI sigue verde y el badge se queda viejo; el
    fallo solo se ve en el log del step.
- **Neutras:**
  - El status `project` de Codecov no está en branch protection; si se quiere bloquear, se añade
    como check obligatorio.
  - `codecov.yml` fija el target en 85%, alineado con JaCoCo y con el umbral del frontend.

## Referencias

- [Codecov Tokens](https://docs.codecov.com/docs/codecov-tokens)
- [codecov-action v5](https://github.com/codecov/codecov-action)
- [Status Badges](https://docs.codecov.com/docs/status-badges)
- [Flags](https://docs.codecov.com/docs/flags)
