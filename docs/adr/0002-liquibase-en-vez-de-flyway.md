# ADR-0002: Liquibase como motor de migraciones + `ddl-auto: validate`

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [`../database.md`](../backend/database.md), [`../architecture.md`](../architecture.md), `src/main/resources/db/changelog/`

## Contexto

El backend arranca sobre Spring Boot 4.0.5 con PostgreSQL 16. El esquema debía versionarse y
aplicarse de forma reproducible en local, tests y producción, sin que Hibernate lo alterara por su
cuenta.

Restricción decisiva: **Spring Boot 4 no auto-configura Flyway**. El equipo venía de un stack donde
Flyway era la opción por defecto y hubo que verificar qué motor arrancaba realmente.

## Decisión

«Usamos Liquibase (`spring-boot-starter-liquibase`) con un changelog maestro en YAML y un changelog
por módulo incluido desde él. Hibernate corre con `ddl-auto: validate` en todos los perfiles.»

- Changelog maestro: `src/main/resources/db/changelog/db.changelog-master.yaml`.
- Cada módulo añade su archivo y se registra con `include` en el maestro.
- Liquibase corre **antes** de que Hibernate valide el esquema.
- Una migración ya aplicada **nunca se edita**: se corrige con una nueva.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Flyway | Muy conocido, SQL plano, sintaxis simple | **Sin auto-configuración en Boot 4**; exigía configuración manual y verificar compatibilidad | El soporte de primera clase en Boot 4 lo tiene Liquibase |
| `ddl-auto: update` | Cero migraciones que escribir | No reproduce cambios, no es auditable, puede destruir datos | Inaceptable en producción |
| SQL manual por entorno | Control absoluto | Sin orden garantizado, sin registro de aplicadas, error humano | No escala ni es reproducible |
| Liquibase + `validate` (elegida) | Auto-configurado, orden garantizado, detecta divergencias al arrancar | XML/YAML más verboso que SQL; curva de aprendizaje | — |

## Consecuencias

- **Positivas:** el esquema se versiona con el código; los tests de integración arrancan con el
  mismo esquema que producción; `validate` convierte una entidad desincronizada en un fallo de
  arranque, no en un bug silencioso.
- **Negativas / deuda asumida:**
  - Cualquier cambio de entidad **exige** su migración o la aplicación no arranca.
  - Editar un changeset ya aplicado rompe el checksum en las bases existentes.
  - Los cambios de esquema deben revisarse con cuidado en PR: no hay vuelta atrás automática.
- **Neutras:** `validate` no crea tablas; en una base vacía hay que aplicar el changelog completo
  antes de arrancar.

## Referencias

- [`../architecture.md` → Base de datos y migraciones](../architecture.md#-base-de-datos-y-migraciones-liquibase)
- [`../database.md`](../backend/database.md)
- [`AGENTS.md` → Trampa 10](../../AGENTS.md)
