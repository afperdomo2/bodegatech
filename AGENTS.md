# AGENTS.md — BodegaTech

## Reglas críticas (leer siempre)

- **NO hacer commits automáticos.** Preparar cambios y dejar que el usuario decida.
- **Comentarios en código:** Solo en métodos públicos complejos con Javadoc + comentarios inline para lógica no-obvia. En servicios: documentar QUÉ hace, CÓMO lo hace (parámetros), y EFECTOS (BD, errores). En helpers privados: Javadoc corto. NO comentar código obvio.
- **BD requerida antes de cualquier comando backend:** `docker compose -f compose.dev.yml up -d`
- **Frontend:** todos los comandos npm/pnpm se ejecutan **dentro de `frontend/`**, no desde la raíz.
- `pnpm build` ejecuta `ng lint && ng build` — el lint falla el build si hay errores.

## Stack

| Capa | Tecnología |
|------|-----------|
| Backend | Java 25 + Spring Boot 4.0.5 + Gradle |
| BD | PostgreSQL 16 (Docker) |
| Migraciones | Liquibase (`spring-boot-starter-liquibase`) |
| Mapeo | MapStruct 1.6.0 + Lombok |
| API Docs | SpringDoc OpenAPI **3.0.3** (3.x obligatorio — ver docs/backend.md) |
| Frontend | Angular **21.2** standalone + Tailwind CSS v4 + pnpm 10.30.3 |

## Comandos rápidos

```bash
# Backend
docker compose -f compose.dev.yml up -d
./gradlew bootRun
./gradlew clean build -x test
./gradlew test jacocoTestReport

# Frontend (siempre desde frontend/)
cd frontend
pnpm start
pnpm build       # lint + build
pnpm lint:fix
pnpm ng generate component features/{feature}/pages/{page} --standalone --skip-tests
pnpm ng generate service core/services/{service}
```

## Documentación obligatoria — leer ANTES de planificar

> ⚠️ Leer el archivo correspondiente COMPLETO antes de planificar o escribir código.
> No asumir — la documentación tiene reglas y trampas que no son evidentes.

- **Arquitectura general, estructura de carpetas, perfiles de Spring:**
  leer `docs/architecture.md` antes de crear módulos, paquetes o perfiles nuevos.

- **Backend (Spring Boot, servicios, controladores, entidades, JPA, índices, queries):**
  leer `docs/backend.md` + cargar skills `java-springboot` y `postgresql-optimization`.

- **Frontend (componentes, signals, routing, DI, forms, HTTP, UI, Tailwind, directivas, testing, etc.):**
  leer `docs/frontend.md` **COMPLETAMENTE** (sección de skills disponibles) y cargar **OBLIGATORIAMENTE** la(s) skill(s) apropiada(s) según la tarea específica. Ver tabla de referencia en `docs/frontend.md`.

- **Convenciones REST, DTOs, envelopes, códigos de error:**
  leer `docs/api-conventions.md` antes de crear o modificar cualquier endpoint o DTO.

- **Build de producción, variables de entorno, Testcontainers:**
   leer `docs/deployment.md` antes de tocar configuración de build, Docker o CI.

## Skills obligatorias por área — Frontend

⚠️ **CARGA AUTOMÁTICA:** Al trabajar en CUALQUIER tarea frontend (bugs, refactoring, features, componentes), cargar **SIEMPRE** la(s) skill(s) correspondiente(s) ANTES de escribir código.

**Usa esta tabla como guía rápida. Ver `docs/frontend.md` para la tabla completa y descripción detallada.**

| Contexto / Keywords | Skills a cargar |
|---|---|
| Cualquier tarea Angular: componentes, signals, forms, HTTP, routing, DI, directivas, tests, CLI, SSR | `angular-developer` |
| UI, layouts, diseño visual, componentes visuales | `frontend-design` |
| Clases y utilities Tailwind v4, responsive, dark mode, layouts | `tailwind-css-patterns` |
| Accesibilidad, WCAG, teclado, screen readers | `accessibility` |

**Cuando en duda:**
- Bug o feature Angular (signals, forms, HTTP, routing, DI, tests, CLI) → carga `angular-developer`
- Nueva página o rediseño visual → `angular-developer` + `frontend-design`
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

## Trampas frecuentes (resumen ejecutivo)

1. **SpringDoc 2.x** rompe Spring Boot 4.x — usar siempre 3.0.3.
2. **Tailwind v4:** `max-w-md` ≠ `max-w-[28rem]`. Usar siempre valores arbitrarios para tamaños.
3. **`<bt-modal>` y `<bt-toast>`** van en `main-layout.html` fuera del `<router-outlet>`.
4. **Modal de edición:** siempre cargar `GET /{id}` al abrir (datos frescos), nunca reutilizar datos del listado.
5. **Campos read-only** en modales: usar `<input readonly>` con `bg-surface-container cursor-not-allowed opacity-75`, no `<p>` plano.
6. **`GlobalExceptionHandler`** requiere checks de SpringDoc en `handleGlobalException` — ver `docs/backend.md`.
7. **MapStruct** requiere `annotationProcessor` además de `implementation` en `build.gradle`.
8. **Tests de integración** usan Testcontainers — Docker debe estar corriendo o fallan.
9. **Frontend lockfile:** si cambias `frontend/package.json`, debes actualizar `frontend/pnpm-lock.yaml` o el CI falla — usar `pnpm install` para actualizar ambos.
10. **Flyway NO tiene auto-config en Spring Boot 4.** Flyway fue removido de la auto-configuración de SB 4. No usar `flyway-core` + esperar auto-config. Usar Liquibase (`spring-boot-starter-liquibase`) que sí tiene auto-config completa con `@Import(DatabaseInitializationDependencyConfigurer.class)`. Consultar `docs/architecture.md` → sección Migraciones.
