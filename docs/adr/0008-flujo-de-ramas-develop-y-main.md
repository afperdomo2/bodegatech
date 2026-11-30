# ADR-0008: Flujo de ramas `develop` → `main`

- **Estado:** Aceptada
- **Fecha:** 2026-11-30
- **Decisores:** Andrés Felipe Perdomo
- **Relacionado:** [`../../CONTRIBUTING.md`](../../CONTRIBUTING.md), `.github/workflows/branch-guard.yml`, `.github/workflows/backend-ci.yml`, `.github/workflows/frontend-ci.yml`

## Contexto

El repositorio trabajaba con una sola rama permanente (`main`) y pushes directos del mantenedor. Con
un solo autor era cómodo, pero `main` no tenía ninguna barrera: un cambio a medias o un test en rojo
podía quedar en la rama estable sin que nada lo impidiera.

Se quiere:

- una rama de integración donde el mantenedor pueda pushar directamente mientras trabaja;
- que `main` solo reciba cambios **promovidos** desde esa integración;
- que ningún cambio llegue a `main` sin pasar por PR y con la CI en verde;
- mantener la simplicidad de un proyecto con un único mantenedor (sin aprobaciones cruzadas).

## Decisión

«Hay dos ramas permanentes: `develop` como integración y `main` como estable. A `main` solo se entra
por PR desde `develop`, con tres checks obligatorios.»

Flujo:

```
feature/* ──PR (squash)──► develop ──PR (merge commit)──► main
hotfix/*  ──PR (squash)──►    ▲                            │
                              └── push directo (mantenedor)
```

Reglas concretas:

- **`develop`**: acepta PR y push directo del mantenedor. Sin force push ni borrado.
- **`main`**: PR obligatorio desde `develop`, 0 aprobaciones, administradores incluidos, sin force
  push ni borrado.
- **Guard**: `.github/workflows/branch-guard.yml` falla si un PR a `main` no viene de `develop`.
  GitHub no permite restringir la rama de origen por configuración; se hace con CI.
- **Checks requeridos**: `backend-tests`, `frontend-tests`, `only-from-develop`.
- **CI en PRs**: se quitaron los `paths` del evento `pull_request` para que los checks siempre se
  ejecuten y puedan ser obligatorios. En `push` se mantienen para ahorrar minutos.
- **Merge**: squash de `feature/*` a `develop`; merge commit de `develop` a `main`.
- **Hotfix**: pasa por `develop`; no hay excepciones en el guard.
- **Sincronización**: tras cada promoción, `develop` se actualiza con `main` para evitar
  divergencia.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Trunk-based: `feature/* → main` | Menos pasos, una sola rama | `main` recibe cambios continuamente; sin colchón de integración | Se buscaba una rama estable separada |
| `develop` sin guard (solo convención) | Cero configuración | Cualquier PR podría ir a `main`; la regla depende de la disciplina | La regla quedaría sin enforcement |
| Git Flow completo (release/hotfix branches) | Muy estructurado | Demasiada ceremonia para un mantenedor único | Sobredimensionado |
| Squash de `develop` a `main` | Historia lineal en `main` | `develop` deja de ser ancestro; el siguiente PR arrastra commits viejos | Ruido en las promociones |
| **`develop` + guard + checks (elegida)** | `main` estable y con CI obligatoria; `develop` ágil | Un paso extra; CI corre en todo PR; protección fuera de Git | — |

## Consecuencias

- **Positivas:** `main` queda siempre verde y auditable; los tests bloquean la promoción; el
  mantenedor conserva la libertad de pushear a `develop`; el origen del PR queda verificado por CI,
  no por disciplina.
- **Negativas / deuda asumida:**
  - **La protección no se versiona en Git**: vive en GitHub. `CONTRIBUTING.md` deja el comando
    `gh api` para recrearla.
  - Todo PR ejecuta backend (Testcontainers) y frontend, incluso si solo cambia documentación. Son
    minutos de CI por PR.
  - `main` acumula merge commits de promoción.
  - `strict` (rama al día) queda desactivado: con merge commits, `main` siempre va un commit por
    delante de `develop` y exigirlo obligaría a sincronizar antes de cada PR.
  - Se exigen **0 aprobaciones** porque GitHub no permite autoaprobar; con otro mantenedor se podría
    subir a 1.
  - Un admin puede desactivar la protección manualmente. La regla disuade y protege del error, no de
    una decisión deliberada.
- **Neutras:** `develop` no se despliega; el perfil `prod` y el pipeline de despliegue quedan igual.

## Referencias

- [`../../CONTRIBUTING.md`](../../CONTRIBUTING.md) — flujo y comandos de administración
- [GitHub — About protected branches](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)
- [GitHub — About rulesets](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets)
