# ADR-0009: Versionado y releases con semantic-release

- **Estado:** Aceptada
- **Fecha:** 2026-11-30
- **Decisores:** Andrés Felipe Perdomo
- **Relacionado:** [`../../CONTRIBUTING.md`](../../CONTRIBUTING.md), `.releaserc.json`, `.github/workflows/release.yml`, `.github/workflows/secrets.yml`, `.githooks/`

## Contexto

El proyecto no tenía releases, tags ni un versionado real: `build.gradle` decía
`0.0.1-SNAPSHOT`, `frontend/package.json` decía `0.0.0` y OpenAPI anunciaba `1.0.0`. Ninguno de los
tres números representaba el estado publicado, y no había forma de responder “¿qué versión está en
`main`?”.

Al mismo tiempo ya se habían adoptado **Conventional Commits**, y el flujo de ramas
`feature → develop → main` con PR y checks obligatorios estaba activo. Eso permite calcular la
versión a partir de los mensajes de commit.

Restricciones:

- `main` no acepta pushes directos, ni siquiera del administrador.
- Un proyecto con un solo mantenedor: se busca automatizar sin añadir ceremonia.
- El repositorio es público: los minutos de GitHub Actions no tienen coste.

## Decisión

«La versión se calcula automáticamente a partir de los Conventional Commits con
**semantic-release**. Al mergear en `main`, un workflow crea el tag `vX.Y.Z` y la GitHub Release con
las notas. La versión de la aplicación se deriva del último tag.»

Reglas:

- **No se edita ninguna versión a mano.** Se elimina la idea de un archivo `VERSION` mantenido a mano.
- semantic-release corre en `push` a `main`, después del merge. **No hace commit ni push**: solo crea
  tag y Release, por lo que no necesita saltarse la protección de ramas.
- `build.gradle` obtiene la versión con `git describe --tags --abbrev=0`; sin tags usa
  `0.0.0-SNAPSHOT`.
- OpenAPI lee la versión del `BuildProperties` generado por Spring Boot.
- Los commits deben cumplir Conventional Commits: lo valida el hook `commit-msg` y de ello depende
  el cálculo de la versión.
- La primera release, `v0.1.0`, se creó manualmente antes de activar semantic-release para fijar la
  base; a partir de ahí el proceso es automático.
- Los hooks locales (`pre-commit`) ejecutan gitleaks, Prettier y ESLint; gitleaks también corre en CI.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| `VERSION` + `set-version.sh` manual | Fácil de entender; control total | Hay que recordar subir la versión antes de cada PR; dos fuentes si algo se olvida | Se descartó al pedirse semantic-release |
| release-please | Abre un PR de release con changelog; encaja con `main` protegido | Un paso más (mergear el PR de release) y configuración adicional | semantic-release era el requisito explícito |
| Sin tags ni releases | Cero trabajo | No se sabe qué está publicado; no hay historial de versiones | Es el problema que se quiere resolver |
| semantic-release escribiendo versión/changelog en `main` | Repo autocontenido | Requiere bypass de la protección o un token con permisos elevados | Contradice la regla de “solo PR a `main`” |
| **semantic-release solo tags/releases (elegida)** | Automático, sin bypass, gratis en repo público | Depende de que los commits sean convencionales; `package.json` no se actualiza | — |

## Consecuencias

- **Positivas:** una sola fuente de versión (el tag); releases y notas automáticas; sin pasos
  manuales ni riesgo de olvidar el bump; no requiere permisos especiales sobre `main`.
- **Negativas / deuda asumida:**
  - **Depende de los mensajes de commit.** Un commit que no siga Conventional Commits no contribuye
    al cálculo; el hook `commit-msg` lo mitiga, pero se puede saltar con `--no-verify`.
  - `frontend/package.json` sigue en `0.0.0`: es un paquete privado y no se publica; la versión real
    es el tag. Si algún día se publica, habrá que sincronizarlo.
  - La versión del JAR depende de que el checkout tenga tags (`fetch-depth: 0` en CI).
  - semantic-release corre **después** del merge: si algo falla, el merge ya ocurrió (aunque el
    código ya pasó por CI).
  - No hay prereleases desde `develop`; solo se publica lo que llega a `main`.
- **Neutras:** GitHub Actions ejecuta la herramienta; GitHub no calcula la versión. El repositorio es
  público, así que no consume minutos pagados.

## Referencias

- [semantic-release](https://semantic-release.gitbook.io/)
- [Conventional Commits](https://www.conventionalcommits.org/)
- [gitleaks](https://github.com/gitleaks/gitleaks)
- [`../../CONTRIBUTING.md` → Releases](../../CONTRIBUTING.md#-releases)
