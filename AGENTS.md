# AGENTS.md — BodegaTech

## Reglas críticas (leer siempre)

- **NO hacer commits automáticos.** Preparar cambios y dejar que el usuario decida.
- **Comentarios en código:** Solo en métodos públicos complejos con Javadoc + comentarios inline para lógica no-obvia. En servicios: documentar QUÉ hace, CÓMO lo hace (parámetros), y EFECTOS (BD, errores). En helpers privados: Javadoc corto. NO comentar código obvio.
- **Preparar `.env` una sola vez antes del backend:** `cp .env.example .env`. `compose.dev.yml` exige `DB_*` (falla sin `.env`) y `application.yml` resuelve `${API_KEY}` sin valor por defecto.
- **🔑 Variables de entorno: anunciarlas y justificarlas ANTES de añadirlas.** Toda variable nueva, modificada o eliminada se declara con el marcador `🔑 ENV` **al inicio del plan** (cambio mediano/grande) o del resumen (cambio pequeño), y se justifica con la checklist de **Variables de entorno — rigor obligatorio**. El marcador se emite **solo si el cambio toca variables**; si no toca ninguna, no se menciona. Si el valor no cambia entre entornos, es un dato de negocio o puede ser una constante, **no es variable de entorno**: no se añade. Las variables existentes sin uso se eliminan en el mismo cambio.
- **BD requerida antes de `bootRun`, `build` con tests o `test`:** `docker compose -f compose.dev.yml up -d`. El compose solo levanta PostgreSQL; backend y frontend corren en local.
- **Frontend:** todos los comandos npm/pnpm se ejecutan **dentro de `frontend/`**, no desde la raíz.
- **Formato del frontend:** tras cualquier cambio en `frontend/`, ejecutar `pnpm exec prettier --write <archivos tocados>` (o `pnpm format`). El `pre-commit` formatea lo staged y lo vuelve a añadir; CI valida con `pnpm format:check`. `pnpm build` **no** ejecuta Prettier.
- **`pnpm build` ejecuta `ng lint && ng build`** — el lint falla el build si hay errores.
- **Hay CI de backend y frontend.** Backend: `backend-ci.yml` ejecuta `./gradlew test jacocoTestReport jacocoTestCoverageVerification` con Java 25. Frontend: `frontend-ci.yml` ejecuta lint, build y `pnpm test:coverage`. Ambos publican la cobertura en Codecov con OIDC. La suite E2E (`frontend-e2e.yml`) corre en nightly, manual y PRs con la label `run-e2e`.
- **Las decisiones de arquitectura se registran como ADR.** Si un cambio es difícil de revertir, transversal, añade una dependencia o cambia contrato/datos/seguridad, crea un ADR con `make adr TITLE="..."` y añádelo a `docs/adr/README.md`. Un ADR aceptado no se edita: se reemplaza por otro.
- **Incidentes y operación: usar `RUNBOOK.md`.** Si un incidente revela un procedimiento o una causa nueva, añádelo a la sección correspondiente y actualiza su fecha de verificación.
- **Nunca push directo a `main`.** Solo entra por PR desde `develop` (guard `only-from-develop` + branch protection). `develop` sí acepta push directo del mantenedor. Ver [`CONTRIBUTING.md`](CONTRIBUTING.md).
- **Hooks obligatorios en local:** ejecutar `make hooks` una vez por clon. `pre-commit` escanea secretos con gitleaks y ejecuta Prettier/ESLint en frontend; `commit-msg` exige Conventional Commits porque semantic-release calcula la versión desde ellos.

## Stack

| Capa | Tecnología |
|------|-----------|
| Backend | Java 25 + Spring Boot 4.0.5 + Gradle |
| BD | PostgreSQL 16 (Docker) |
| Migraciones | Liquibase (`spring-boot-starter-liquibase`) |
| Mapeo | MapStruct 1.6.0 + Lombok |
| API Docs | SpringDoc OpenAPI **3.0.3** (3.x obligatorio — ver docs/backend/README.md) |
| Frontend | Angular **21.2** standalone + Tailwind CSS v4 + pnpm 10.30.3 + Node 22 (`.nvmrc`) |

## Comandos rápidos

```bash
# Backend (desde la raíz)
cp .env.example .env                        # una vez
docker compose -f compose.dev.yml up -d     # solo PostgreSQL
./gradlew bootRun
./gradlew clean build -x test               # compila sin tests ni BD
./gradlew test                              # Testcontainers → Docker requerido
./gradlew test --tests "com.afperdomo.bodegatech.module.product.*"

# Frontend (siempre desde frontend/)
cd frontend
pnpm start
pnpm build       # lint + build
pnpm test        # Vitest (@angular/build:unit-test)
pnpm test --include=src/app/app.spec.ts   # un solo spec; OJO: sin `--`
pnpm lint:fix
pnpm format      # Prettier (reescribe)
pnpm format:check
pnpm ng generate component features/{feature}/pages/{page} --standalone --skip-tests
pnpm ng generate service core/services/{service}

# Tests (desde la raíz)
make test-backend          # suite completa del backend (Docker)
make test-backend-coverage # suite + reporte y umbral JaCoCo (85/75)
make test-frontend         # Vitest, sin watch
make test                  # backend + frontend
make test-e2e              # E2E Playwright + backend real (exige :8080 libre)
make e2e-up                # PostgreSQL aislado para E2E (:5433)

# Documentación
make adr TITLE="Caché de catálogo"  # crea docs/adr/0007-....md desde la plantilla
make docs-check                     # enlaces, índice de docs y numeración de ADR

# Hooks
make hooks                          # instala .githooks (gitleaks + lint/formato)
```

> Cobertura: `./gradlew test jacocoTestReport jacocoTestCoverageVerification` → `build/reports/jacoco/test/html/index.html`. JaCoCo 0.8.16, umbral 85% líneas / 75% ramas y excluye `*MapperImpl`.

## Documentación obligatoria — leer ANTES de planificar

> ⚠️ Leer el archivo correspondiente COMPLETO antes de planificar o escribir código.
> No asumir — la documentación tiene reglas y trampas que no son evidentes.
>
> Para contribuir como persona, la guía es [`CONTRIBUTING.md`](CONTRIBUTING.md); este archivo
> gobierna a los agentes.

- **Mapa de documentación:**
  consultar `docs/README.md` para saber qué documento leer según la tarea.

- **Arquitectura general, estructura de carpetas, perfiles de Spring:**
  leer `docs/architecture.md` antes de crear módulos, paquetes o perfiles nuevos.

- **Variables de entorno, defaults y secretos:**
  leer `docs/operations/configuration.md` antes de añadir o cambiar configuración. Es el catálogo canónico;
  `docs/operations/deployment.md` cubre el despliegue.

- **Decisiones de arquitectura (ADR):**
  leer `docs/adr/README.md` y los ADRs que toquen el área antes de cambiar algo ya decidido.
  Cuando un ADR y otra fuente discrepan sobre el *porqué*, manda el ADR.

- **Operación e incidentes:**
  consultar `RUNBOOK.md` antes de tocar datos, infraestructura o secretos. Los comandos
  destructivos están marcados con 🧨.

- **Backend (Spring Boot, servicios, controladores, entidades, JPA, índices, queries):**
  leer `docs/backend/README.md` + cargar skills `java-springboot` y `postgresql-optimization`.
  Todo listado paginado nuevo sigue la sección **Listados paginados** de `docs/backend/README.md`.

- **Tests del backend (unitarios, contrato HTTP, persistencia):**
  leer `docs/backend/testing.md` antes de crear o modificar módulos, servicios, endpoints,
  repositorios o queries. Ahí están el inventario, las convenciones, la cobertura y la deuda conocida.

- **Frontend (componentes, signals, routing, DI, forms, HTTP, UI, Tailwind, directivas, testing, etc.):**
  leer `docs/frontend/README.md` **COMPLETAMENTE** (sección de skills disponibles) y cargar **OBLIGATORIAMENTE** la(s) skill(s) apropiada(s) según la tarea específica.
  Si la tarea incluye una tabla o listado paginado, leer también **Patrón obligatorio de tablas** y **Estado de tabla en la URL**.

- **Tests del frontend (Vitest, fixtures, mocks, cobertura):**
  leer `docs/frontend/testing.md` antes de añadir o modificar `*.spec.ts`.
  Ahí están el inventario, las convenciones, los helpers de `src/testing/` y el umbral.

- **Convenciones REST, DTOs, envelopes, códigos de error:**
  leer `docs/backend/api-conventions.md` antes de crear o modificar cualquier endpoint o DTO. Errores
  en RFC 9457 y paginación estricta (ver Trampas 13–14).

- **Build de producción, variables de entorno, Testcontainers, CI:**
  leer `docs/operations/deployment.md` antes de tocar configuración de build, Docker o CI.

## Skills obligatorias por área — Frontend

⚠️ **CARGA AUTOMÁTICA:** Al trabajar en CUALQUIER tarea frontend (bugs, refactoring, features, componentes), cargar **SIEMPRE** la(s) skill(s) correspondiente(s) ANTES de escribir código.

**Usa esta tabla como guía rápida. Ver `docs/frontend/README.md` para la tabla completa y descripción detallada.**

| Contexto / Keywords | Skills a cargar |
|---|---|
| Cualquier tarea Angular: componentes, signals, forms, HTTP, routing, DI, directivas, tests, CLI, SSR | `angular-developer` |
| UI, layouts, diseño visual, componentes visuales | `frontend-design` |
| Jerarquía visual, spacing, tipografía, sombras, "se ve amateur" | `refactoring-ui` |
| Estados, feedback, skeleton, botones con loading, microinteracciones | `microinteractions` |
| Duraciones, easings, animaciones, `prefers-reduced-motion` | `motion-system` |
| Clases y utilities Tailwind v4, responsive, dark mode, layouts | `tailwind-css-patterns` |
| Accesibilidad, WCAG, teclado, screen readers | `accessibility` |

**Cuando en duda:**
- Bug o feature Angular (signals, forms, HTTP, routing, DI, tests, CLI) → carga `angular-developer`
- Nueva página o rediseño visual → `angular-developer` + `frontend-design` + `refactoring-ui`
- Loading, feedback async o skeleton → `angular-developer` + `microinteractions` (+ `motion-system` si hay animación)
- Duda de utilidades/clases Tailwind v4 → `angular-developer` + `tailwind-css-patterns`
- Auditoría de accesibilidad → `accessibility`

## Skills obligatorias por área — Backend / Infra

| Contexto / Keywords | Skills a cargar |
|---|---|
| Spring Boot, controladores, JPA, validación, ProblemDetail, configuración | `java-springboot` |
| Tests unitarios JUnit 5/AssertJ/Mockito | `java-junit` |
| Tests de integración con Testcontainers | `java-testcontainers` |
| Javadoc y documentación de tipos Java | `java-docs` |
| PostgreSQL, JSONB, índices, queries, optimización | `postgresql-optimization` |
| Docker Compose (servicios, healthchecks, volúmenes, redes) | `docker-compose-patterns` |
| Terraform / AWS (S3, SQS, Lambda, IAM) | `terraform-engineer` |

> `.agents/skills/` está gitignored; las skills se declaran en `skills-lock.json`. Si faltan, restaurar con `npx -y skills@latest experimental_install`.

## Tests obligatorios por cambio

| Cambio | Test obligatorio |
|---|---|
| Servicio o regla de negocio | `*ServiceTest` unitario con Mockito |
| Endpoint o controlador | `*ApiContractTest` con `@WebMvcTest`: camino feliz + error principal |
| `@Query`, repositorio o `Specification` | `*RepositoryTest` / `SpecificationsTest` con Testcontainers |
| Corrección de bug | Test de regresión en la suite que corresponda |
| Módulo nuevo | Las tres capas según apliquen + fila en `docs/backend/testing.md` |

- No se considera terminado un cambio con lógica nueva si no trae su test.
- Un cambio solo de documentación o configuración sin lógica no requiere test.
- **No crear tests para código generado** (`*MapperImpl`, DTOs, entidades, getters).
  JaCoCo los excluye; los mappers con lógica propia sí se testean.
- Toda suite nueva o modificada se refleja en `docs/backend/testing.md` (inventario, totales y cobertura).
- **Frontend:** toda suite nueva o modificada se refleja en `docs/frontend/testing.md`.
  Componente, state service o servicio nuevo → su `*.spec.ts` co-locado.
- Estado rápido de cobertura por módulo: `./scripts/check-testing.sh` (advisory).
- Convenciones y comandos: `docs/backend/testing.md`. No duplicar aquí.

## 🔑 Variables de entorno — rigor obligatorio

El marcador `🔑 ENV` se muestra **solo cuando el cambio realmente añade, modifica, renombra o elimina** una variable de entorno. Si el cambio **no toca ninguna variable**, no se escribe nada: ni la línea, ni una nota aclarando que no se añaden variables. La alerta no es un recordatorio genérico de cada iteración; es un aviso puntual del cambio concreto.

Cuando el cambio sí toca variables, el plan (o el resumen si es un cambio pequeño) **abre con esta línea**, indicando la acción real:

> 🔑 **ENV — revisar antes de empezar:** este cambio [añade | modifica | elimina] variables de entorno.

Aplica a **todas** las variables del proyecto (`.env.example`, `application*.yml`, `compose*.yml`, `Dockerfile`, Terraform, CI y `frontend/config.json`), no solo a las de desarrollo. El marcador existe para que sea imposible pasar por alto el cambio al inicio de la iteración, sin convertirse en ruido en los cambios que no tocan configuración.

### Cuándo una variable de entorno está justificada

Solo si cumple **al menos una**:

- cambia entre entornos (`dev`/`staging`/`prod`/local) sin recompilar;
- es un secreto que no puede vivir en el repositorio;
- la inyecta la plataforma (Docker/ECS/K8s/CI/AWS) o un secret manager;
- permite operar sin desplegar (por ejemplo, activar un bootstrap puntual).

**No** la justifican: un valor que nunca cambia, un dato de negocio (va a BD), una preferencia de UI (va al código o a `config.json`) ni un «por si acaso». Ante la duda, **no se añade**.

### Obligaciones del mismo cambio

| Elemento | Qué debe quedar |
|---|---|
| `.env.example` (solo dev) | Variable, valor de ejemplo y comentario de grupo; el detalle vive en `configuration.md` |
| `application*.yml` | Consumo real; default explícito `${VAR:default}` si es opcional |
| `docs/operations/configuration.md` | Fila en el catálogo: perfil, obligatoria/default, descripción y si es secreta |
| `docs/operations/deployment.md` | Solo si cambia el despliegue; el catálogo completo vive en `configuration.md` |
| `compose*.yml` / `Dockerfile` / Terraform / CI | Solo si el despliegue la necesita |
| Tests | Valor de test o `@SpringBootTest(properties = "...")`; nunca leer `.env` |
| Código | Referencia real: si nadie la lee, no se declara |

### Reglas duras

- **Nada de variables huérfanas:** si se declara y no se consume, se elimina. Auditar con el comando de abajo.
- **Una sola fuente de verdad por perfil:** no duplicar la misma clave con defaults distintos entre `application.yml` y `application-{perfil}.yml`.
- **Secretos:** vacíos en `.env.example`, marcados como secretos en `docs/operations/configuration.md`; nunca con valor real ni en logs.
- **Obligatoria = falla al arrancar:** si la app no funciona sin ella, `${VAR}` sin default (como `API_KEY`); si puede funcionar, `${VAR:default}`.
- **Frontend:** la SPA no lee variables de Spring; usa `config.json` (`API_URL`, `REGISTRATION_ENABLED`). No añadir variables de backend al frontend.
- **No renombrar en silencio:** cambiar el nombre o el default es breaking; se documenta en el plan y, si aplica, en un ADR.

### Auditoría rápida (advisory)

```bash
# Variables declaradas en .env.example que ningún código/config referencia
grep -oE '^[A-Z_][A-Z0-9_]*=' .env.example | tr -d '=' | while read -r v; do
  grep -rq -- "$v" src/main/resources compose.dev.yml Dockerfile scripts frontend/src 2>/dev/null \
    || echo "🔑 SIN USO: $v"
done
```

## CI

`.github/workflows/frontend-ci.yml` corre en push a `main` y `develop` solo si cambia `frontend/**`, y en pull requests a `main` y `develop` siempre: setup pnpm + Node 22 → `pnpm install --frozen-lockfile` → `pnpm lint` → `pnpm format:check` → `pnpm build` → `pnpm test:coverage` → upload a Codecov (OIDC, flag `frontend`). Si cambias `frontend/package.json`, actualiza `frontend/pnpm-lock.yaml` o el CI falla. `frontend/angular.json` declara `cli.packageManager: "npm"` aunque el proyecto use pnpm: tras `ng add`/`ng update`, revisa que el lockfile de pnpm siga sincronizado.

`.github/workflows/backend-ci.yml` corre en push a `main` y `develop` cuando cambian `src/main/**`, `src/test/**`, `build.gradle`, `settings.gradle` o `gradle/**`, y en pull requests a `main` y `develop` siempre: setup Java 25 (Temurin) → `./gradlew test jacocoTestReport jacocoTestCoverageVerification --no-daemon` → upload a Codecov (OIDC, flag `backend`). Testcontainers usa el Docker del runner; los reportes de tests y JaCoCo se suben como artefacto.

`.github/workflows/frontend-e2e.yml` corre en schedule (03:00 UTC), `workflow_dispatch` y pull requests con la label `run-e2e`: setup pnpm + Node 22 → `playwright install --with-deps chromium` → setup Java 25 → `./scripts/e2e.sh` (PostgreSQL aislado en `:5433` + backend en `:8080` + Playwright) → artefactos en fallo. No bloquea PRs todavía. Ver `docs/frontend/testing.md` y ADR-0019.

`.github/workflows/secrets.yml` ejecuta gitleaks en push/PR a `main` y `develop`. `.github/workflows/release.yml` ejecuta semantic-release al mergear en `main` y crea el tag `vX.Y.Z` y la GitHub Release; depende de que los commits sigan Conventional Commits.

## Terraform (infra AWS)

- Guía completa: `terraform/README.md`. Módulo compartido `terraform/modules/image-processing`; roots independientes en `terraform/environments/{dev,prod}`; el bucket de state se crea una vez con `terraform/bootstrap/state`.
- Requiere Terraform >= 1.11 (locking nativo de S3). `*.tfvars`, state y `*.tfplan` están gitignored.
- Cargar `terraform-engineer` antes de tocar `.tf`. No ejecutar `apply` sin confirmación explícita del usuario.

## Trampas frecuentes (resumen ejecutivo)

1. **SpringDoc 2.x** rompe Spring Boot 4.x — usar siempre 3.0.3.
2. **Tailwind v4:** `max-w-md` ≠ `max-w-[28rem]`. Usar siempre valores arbitrarios para tamaños.
3. **`<bt-modal>` y `<bt-toast>`** van en `main-layout.html` fuera del `<router-outlet>`.
4. **Modal de edición:** siempre cargar `GET /{id}` al abrir (datos frescos), nunca reutilizar datos del listado.
5. **Campos read-only** en modales: usar `<input readonly>` con `bg-surface-container cursor-not-allowed opacity-75`, no `<p>` plano.
6. **`GlobalExceptionHandler`** requiere checks de SpringDoc en `handleUnexpected` — ver `common/exception/GlobalExceptionHandler.java` (`docs/backend/README.md` aún lo llama `handleGlobalException`).
7. **MapStruct** requiere `annotationProcessor` además de `implementation` en `build.gradle`.
8. **Tests de integración** usan Testcontainers — Docker debe estar corriendo o fallan (el error es de conexión, no de compilación).
9. **Frontend lockfile:** si cambias `frontend/package.json`, debes actualizar `frontend/pnpm-lock.yaml` o el CI falla — usar `pnpm install` para actualizar ambos.
10. **Flyway NO tiene auto-config en Spring Boot 4.** Usar Liquibase (`spring-boot-starter-liquibase`), que sí está auto-configurado y corre antes de Hibernate. Consultar `docs/architecture.md` → sección Migraciones.
11. **`-parameters` obligatorio en el bytecode.** Sin ese flag, Spring Framework 7 devuelve 500 en todo endpoint con `@RequestParam`/`@PathVariable`. Gradle lo añade solo; el compilador del IDE (VSCode → `bin/main`) no. Todo `@RequestParam`/`@PathVariable` lleva nombre explícito y en desarrollo se usa `./gradlew bootRun`.
12. **No hay `server.servlet.context-path`.** Cada controlador declara `/api/...` en su `@RequestMapping`; los controladores nuevos deben incluir el prefijo `/api/`. Actuator queda en la raíz (`/actuator/...`) pero en el puerto de management (`8081`), separado de la API.
13. **Errores = RFC 9457 `ProblemDetail`** (`application/problem+json`): validación 400 expone `errors`, negocio 409. `ApiResponse` se usa solo para éxitos. Un parámetro inválido (`page`, `size`, `sortBy`, `direction`, `days`) es 400, no 500 ni un valor corregido en silencio.
14. **`PagedResponse`:** `items`, `currentPage`, `pageSize`, `totalElements`, `totalPages`, `isLast`. `size` va de 1 a 100 y `direction` acepta `ASC`/`DESC` sin distinguir mayúsculas.
15. **ESLint del frontend:** `@typescript-eslint/no-explicit-any` y `consistent-type-imports` son `error`; `pnpm build` corre lint antes del build.
16. **Módulo nuevo sin tests o `docs/backend/testing.md` desactualizado.** Todo módulo nuevo actualiza el inventario, los totales y la cobertura de `docs/backend/testing.md`. Ver **Tests obligatorios por cambio**.
17. **La imagen se ve en la vista previa pero desaparece al volver al producto.** La SPA pinta el `preview` local; el producto solo muestra imágenes `READY`, y eso depende del callback de la Lambda. Si el callback no llega, la fila se queda en `PROCESSING`. Casi siempre es el túnel de Cloudflare caído o con una URL vieja: `make tunnel`, pegar la URL en `terraform/environments/dev/terraform.tfvars` (`backend_api_url`, **sin** `/api`), correr `make tf-plan && make tf-apply` y comprobar con `make aws-doctor`. Detalle y playbook: RUNBOOK §3.5.
18. **Variable de entorno sin anunciar, sin justificar o huérfana.** Toda variable nueva, cambiada o eliminada se marca con `🔑 ENV` al inicio del plan/resumen, se justifica con **Variables de entorno — rigor obligatorio** y se sincroniza en `.env.example`, `application*.yml` y `docs/operations/configuration.md`. La marca aparece **solo si el cambio toca variables de entorno**; no se emite en cambios que no las tocan. Si el valor puede ser constante, columna de BD o derivarse de otra variable, no es variable de entorno.

## Planes y resúmenes de cambios

### Cuánto detalle
- **Cambio pequeño** (1-2 archivos, sin UI, datos ni flujo nuevo): resumen de 3 líneas, sin diagramas.
- **Cambio mediano o grande** (UI nueva, flujo nuevo, cambios en datos o API, 3+ archivos): presenta un plan antes de escribir código y espera mi aprobación.

### Formato del plan
Incluye solo las secciones que apliquen al cambio:
1. **Objetivo**: qué se logra, en 2 líneas.
2. **Interfaz** (si hay UI web, móvil o de escritorio): wireframe ASCII del antes y del después, y los estados relevantes (cargando, vacío, error).
3. **Flujo**: diagrama ASCII del recorrido de punta a punta, según la arquitectura del proyecto (por ejemplo: pantalla → estado → servicio → API → lógica → base de datos; o evento → proceso → resultado).
4. **Datos y contratos**: esquema de datos antes/después; endpoints o interfaces nuevas con entrada y salida. Si toca variables de entorno, añade la tabla `🔑 ENV | antes | después | obligatoria/default | secreto | perfiles` y marca cada fila con `[NUEVA]`, `[CAMBIA]` o `[ELIMINA]`.
5. **Archivos**: tabla `archivo | qué cambia | por qué`. Explica el efecto del cambio, no solo el nombre del archivo.
6. **Decisiones y riesgos**: si hay dos o más formas razonables, preséntalas con pros y contras y espera mi decisión. Señala qué podría romperse.
7. **Verificación**: cómo comprobar que funciona (pruebas, pasos manuales). Indica qué archivos de test se añaden o actualizan y el comando exacto.

### Reglas para los diagramas
- Usa ASCII (máximo 80 columnas). No uses Mermaid en la terminal.
- Marca `[NUEVO]` lo que se agrega y `[CAMBIA]` lo que se modifica; lo demás es existente.
- Un diagrama por idea; no dibujes lo que no cambia ni lo que es obvio.
- Si el plan es grande, guárdalo también en `docs/plans/<nombre>.md` con diagramas Mermaid y dime la ruta.

### Al terminar
Resume lo hecho con un diagrama del flujo resultante, qué cambió en la UI o en los datos, las diferencias respecto al plan y lo que falta por verificar. Si el cambio tocó variables de entorno, incluye el bloque `🔑 ENV` con la tabla antes/después y el resultado de la auditoría de variables huérfanas. Si cambió el inventario o los totales de tests, actualiza `docs/backend/testing.md`.
