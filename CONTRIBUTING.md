# 🤝 Contribuir a BodegaTech

Gracias por el interés. Esta guía es para **personas**. Si eres un agente de IA, tu referencia es
[`AGENTS.md`](AGENTS.md); las reglas de tests y documentación son las mismas.

---

## 📋 Antes de empezar

| Herramienta | Versión | Para qué |
|---|---|---|
| Java | 25 | Backend (Gradle lo resuelve con el toolchain) |
| Docker + Compose | reciente | PostgreSQL local y Testcontainers |
| Node.js | 22 (`.nvmrc`) | Frontend |
| pnpm | 10.30.3 | Gestión de dependencias del frontend |
| gitleaks | opcional | Escaneo local de secretos (CI lo ejecuta siempre) |
| Terraform | >= 1.11 | Solo si tocas infraestructura AWS |

- Docker debe estar corriendo antes de `make backend` y de `make test`.
- Empieza por el mapa de [`docs/README.md`](docs/README.md).
- Lee [`docs/architecture.md`](docs/architecture.md) antes de crear módulos o perfiles nuevos.
- Para backend: [`docs/backend/README.md`](docs/backend/README.md) y [`docs/backend/testing.md`](docs/backend/testing.md).
- Para frontend: [`docs/frontend/README.md`](docs/frontend/README.md) y [`docs/frontend/testing.md`](docs/frontend/testing.md).

## 🚀 Puesta en marcha

```bash
git clone https://github.com/afperdomo2/bodegatech.git
cd bodegatech
cp .env.example .env          # completa API_KEY; AWS es opcional (docs/operations/configuration.md)
make env-check                # valida el contrato local antes de arrancar
make setup                    # .env + dependencias del frontend + PostgreSQL
make backend                  # API en http://localhost:8080
make frontend                 # SPA en http://localhost:4200 (otra terminal)
```

Comprobar que responde:

```bash
curl -s http://localhost:8081/actuator/health
# → {"status":"UP",...}
```

Si algo falla al arrancar, está en [`RUNBOOK.md`](RUNBOOK.md), no en esta guía.

### Hooks de Git

El repo versiona hooks en `.githooks/`. Se instalan una vez por clon:

```bash
make hooks        # git config core.hooksPath .githooks
```

- `pre-commit`: escanea secretos en lo staged con `gitleaks` (si está instalado) y, si hay cambios
  en `frontend/`, formatea esos archivos con Prettier (los vuelve a añadir al staging) y ejecuta
  `pnpm lint`. Un commit no falla por formato; si falla, es por lint.
- `commit-msg`: exige Conventional Commits.

Se pueden saltar con `--no-verify`, pero CI ejecuta gitleaks igualmente. `gitleaks` es opcional en
local: sin él, el hook avisa y continúa.

## 🌿 Ramas y Pull Requests

Hay dos ramas permanentes:

```
feature/* ──PR (squash)──► develop ──PR (merge commit)──► main
hotfix/*  ──PR (squash)──►    ▲                            │
                              └── push directo (mantenedor)
```

| Rama | Recibe cambios | Protección |
|---|---|---|
| `main` | Solo PR desde `develop` | Push directo bloqueado; checks obligatorios |
| `develop` | PR o push directo del mantenedor | Sin force push ni borrado |

### Ramas de trabajo

Crea una rama corta **desde `develop`**, con prefijo por tipo de cambio:

| Prefijo | Uso |
|---|---|
| `feat/` | Funcionalidad nueva |
| `fix/` | Corrección de bug |
| `docs/` | Solo documentación |
| `test/` | Solo tests |
| `chore/` | Build, dependencias, CI, configuración |
| `refactor/` | Cambio interno sin cambiar comportamiento |

```bash
git switch develop
git pull
git switch -c feat/descripcion-corta
```

- Un PR por cambio coherente. Evita mezclar refactor + feature + formateo.
- `feature → develop`: PR y **squash merge**.
- `develop → main`: PR y **merge commit** (no squash).
- No hagas push directo a `main`: lo bloquea el guard `only-from-develop`.
- **Hotfix:** `hotfix/… → develop → main`. No hay excepciones en el guard.
- Tras mergear `develop → main`, sincroniza para evitar divergencia:

```bash
git switch develop
git merge main
git push origin develop
```

### Checks obligatorios en `main`

| Check | Qué valida |
|---|---|
| `backend-tests` | Tests + cobertura JaCoCo (incluye Testcontainers) |
| `frontend-tests` | Lint, build, tests y cobertura |
| `only-from-develop` | El PR viene de `develop` |

El merge queda bloqueado hasta que los tres estén en verde. Todos los PR ejecutan la CI completa,
aunque solo cambien documentación.

### Configuración del repositorio (mantenedor)

La protección vive en GitHub, no en Git. Para recrearla:

```bash
# main: PR obligatorio, admin incluido, sin force push ni borrado
gh api --method PUT repos/afperdomo2/bodegatech/branches/main/protection --input - <<'JSON'
{
  "required_status_checks": {
    "strict": false,
    "contexts": ["backend-tests", "frontend-tests", "only-from-develop"]
  },
  "enforce_admins": true,
  "required_pull_request_reviews": {
    "dismiss_stale_reviews": false,
    "require_code_owner_reviews": false,
    "required_approving_review_count": 0
  },
  "restrictions": null,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_conversation_resolution": false
}
JSON

# develop: push directo permitido; sin force push ni borrado
gh api --method PUT repos/afperdomo2/bodegatech/branches/develop/protection --input - <<'JSON'
{
  "required_status_checks": null,
  "enforce_admins": true,
  "required_pull_request_reviews": null,
  "restrictions": null,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_conversation_resolution": false
}
JSON
```

> `required_approving_review_count: 0` es deliberado: GitHub no permite autoaprobar, así que exigir
> una aprobación bloquearía al mantenedor único.

## 📝 Commits

Usamos [Conventional Commits](https://www.conventionalcommits.org/):

```
<tipo>(<alcance opcional>): <resumen en imperativo>
```

| Tipo | Cuándo |
|---|---|
| `feat` | Funcionalidad nueva |
| `fix` | Corrección de bug |
| `docs` | Documentación |
| `test` | Tests |
| `refactor` | Cambio interno sin alterar comportamiento |
| `perf` | Mejora de rendimiento |
| `chore` | Dependencias, build, configuración |
| `ci` | Cambios en workflows de CI |

Ejemplos:

```
feat(product): agregar filtro por categoría
fix(inventory): evitar stock negativo en la salida
docs(testing): actualizar inventario de suites
test(category): cubrir duplicados de nombre
```

- Resumen en **imperativo y minúscula**, sin punto final.
- El cuerpo (opcional) explica el **porqué**, no el qué.
- Un commit = un cambio lógico.

## ✅ Tests obligatorios

No se considera terminado un cambio de lógica sin su test.

| Cambio | Test obligatorio |
|---|---|
| Servicio o regla de negocio | `*ServiceTest` unitario con Mockito |
| Endpoint o controlador | `*ApiContractTest` con `@WebMvcTest` (camino feliz + error principal) |
| `@Query`, repositorio o `Specification` | `*RepositoryTest` / `SpecificationsTest` con Testcontainers |
| Corrección de bug | Test de regresión en la suite que corresponda |
| Módulo nuevo | Las tres capas que apliquen + fila en `docs/backend/testing.md` |

```bash
make test                    # backend + frontend (Docker requerido)
make test-backend            # solo backend
make test-frontend           # solo frontend
make test-class TESTS="com.afperdomo.bodegatech.module.product.*"
```

Un solo spec del frontend (desde `frontend/`, sin `--`):

```bash
pnpm test --include=src/app/app.spec.ts
```

Cobertura (umbral JaCoCo **85% líneas / 75% ramas**):

```bash
make test-backend-coverage    # → build/reports/jacoco/test/html/index.html
make test-frontend-coverage   # → frontend/coverage/index.html
```

No se testean DTOs, entidades ni `*MapperImpl` (código generado). Los mappers con lógica propia, sí.

## 🧱 Convenciones

### Backend

- Paquete por módulo: `module/{nombre}/{controller,service,repository,entity,dto,mapper}`.
- Cada controlador declara su ruta completa con prefijo `/api/...`.
- Errores con `ProblemDetail` (RFC 9457); `ApiResponse` solo para 2xx.
- Javadoc en métodos públicos complejos: qué hace, parámetros y efectos (BD, errores).
- Detalle en [`docs/backend/README.md`](docs/backend/README.md).

### Frontend

- Angular standalone + signals; componentes en `features/` y reutilizables en `shared/components/bt-*`.
- Tailwind v4: tamaños con valores arbitrarios (`max-w-[28rem]`), no `max-w-md`.
- `pnpm build` ejecuta `ng lint && ng build`; el lint es bloqueante.
- Detalle en [`docs/frontend/README.md`](docs/frontend/README.md).

## 🗄️ Base de datos

- El esquema lo gobierna **Liquibase**; `ddl-auto` es `validate`.
- Cada cambio de entidad requiere un **changeset nuevo** incluido en
  `src/main/resources/db/changelog/db.changelog-master.yaml`.
- **Nunca edites un changeset ya aplicado**: rompe el checksum. Corrige con uno nuevo.
- Prueba la migración desde cero: `make reset && make backend`.

## 📚 Documentación

Actualiza lo que corresponda en el mismo PR:

| Si cambias… | Actualiza |
|---|---|
| Suites o cobertura del backend | `docs/backend/testing.md` |
| Suites o cobertura del frontend | `docs/frontend/testing.md` |
| Una decisión de arquitectura | Un ADR en `docs/adr/` (`make adr TITLE="..."`) |
| Un procedimiento de incidente | `RUNBOOK.md` |
| Comandos, stack o arranque | `README.md` |
| Contrato de API | `docs/backend/api-conventions.md` y el código |

## 🔍 Checklist de Pull Request

Se aplica también desde [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md).

- [ ] `make test` en verde (o justifico por qué no aplica).
- [ ] La lógica nueva trae su test.
- [ ] Hay migración Liquibase si cambió una entidad.
- [ ] Actualicé `docs/backend/testing.md` / `docs/frontend/testing.md` si cambió el inventario.
- [ ] Registré un ADR si es una decisión de arquitectura.
- [ ] Actualicé `RUNBOOK.md` si hay un procedimiento nuevo.
- [ ] No incluí secretos (`.env`, `*.tfvars`, claves, dumps).
- [ ] El CI está en verde.

## 🐞 Bugs, ideas y seguridad

- **Bug:** usa la plantilla de issue. Incluye pasos para reproducir, resultado esperado y real,
  entorno (SO, Java/Node, Docker) y logs relevantes.
- **Idea:** usa la plantilla de propuesta y explica el problema antes de la solución.
- **Seguridad:** no abras un issue público con una clave o un detalle explotable. Rota el secreto
  primero y contacta al mantenedor por privado.

## 🚀 Releases

Las releases son automáticas con [semantic-release](https://semantic-release.gitbook.io/). **No se
edita la versión a mano**: se deriva de los Conventional Commits.

1. Los cambios llegan a `develop` con commits convencionales.
2. Al mergear `develop → main`, `.github/workflows/release.yml` analiza los commits desde el último
   tag.
3. semantic-release crea el tag `vX.Y.Z` y la GitHub Release con las notas.

| Commits incluidos | Versión |
|---|---|
| `fix` | PATCH (`0.1.1`) |
| `feat` | MINOR (`0.2.0`) |
| `feat!` o `BREAKING CHANGE:` | MAJOR (`1.0.0`) |
| `docs`, `test`, `ci`, `chore` | No genera release |

La versión de la aplicación se lee del último tag (`git describe --tags --abbrev=0`). La primera
release, `v0.1.0`, se creó manualmente antes de activar semantic-release para fijar la base.

## 📄 Licencia

Este proyecto se distribuye bajo **PolyForm Noncommercial 1.0.0** (ver [`LICENSE.md`](LICENSE.md)):
puedes clonarlo, usarlo, modificarlo y compartirlo con fines **no comerciales**. El uso comercial
requiere una licencia aparte; contacta a [@afperdomo2](https://github.com/afperdomo2).

Al enviar una contribución aceptas que se publique bajo la misma licencia y confirmas que tienes
derecho a aportarla.
