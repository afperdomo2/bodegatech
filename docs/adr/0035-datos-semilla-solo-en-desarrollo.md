# ADR-0035: Datos semilla solo en el entorno de desarrollo

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0002](0002-liquibase-en-vez-de-flyway.md), [`../architecture.md`](../architecture.md), [`../backend/database.md`](../backend/database.md)

> **Nota de numeración:** este ADR se creó originalmente como ADR-0015. Se renumeró a ADR-0035
> para resolver la colisión con [ADR-0015](0015-endurecimiento-de-la-configuracion-de-arranque.md).

## Contexto

El entorno de desarrollo arrancaba con la base de datos vacía. Para revisar el dashboard, los
reportes y los listados había que crear a mano categorías, unidades, proveedores, productos,
stock y movimientos; además, los reportes necesitan **histórico repartido en varios días**, algo
que no se consigue cómodamente dando de alta registros desde la UI.

Al mismo tiempo, el seed no puede llegar ni a `test` ni a `prod`: los tests de integración asumen
un esquema sin datos y producción no debe contener registros de ejemplo. Tampoco se quieren
contraseñas ni usuarios sembrados en migraciones: el primer `ADMIN` se crea con
`AdminBootstrap` (`APP_ADMIN_*`), tal como fija [`../backend.md`](../backend/README.md).

## Decisión

«El perfil `dev` usa un changelog propio (`db.changelog-dev.yaml`) que incluye el maestro más un
changeset de datos semilla. `test` y `prod` siguen usando `db.changelog-master.yaml`, así que el
seed no forma parte de su camino de migración.»

- `application-dev.yml` sobreescribe `spring.liquibase.change-log` con el changelog dev.
- El seed vive en `db/changelog/seed/V20261201003__seed_dev_data.sql` y usa UUIDs fijos.
- Una **precondición** lo aplica solo si las tablas de catálogo/stock están vacías; en otro caso
  Liquibase lo marca `MARK_RAN` y no toca datos existentes.
- Las fechas son relativas (`now() - interval 'N days'`) para que dashboard y reportes sigan
  teniendo datos aunque el seed se aplique meses después.
- El seed no crea usuarios ni imágenes: los usuarios salen de `AdminBootstrap` y del registro; las
  imágenes quedan en `NULL` y la SPA muestra el placeholder.
- `make seed` recrea el volumen de PostgreSQL y arranca el backend para aplicar el seed desde cero.
  Es un comando **destructivo** y así se documenta.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| `context: dev` en el changelog maestro | Un solo changelog | Liquibase ejecuta todos los changesets si no se declara contexto; basta olvidarlo en un entorno para sembrar datos reales | Riesgo silencioso en prod/test |
| Seeder Java con `@Profile("dev")` | Usa servicios y respeta reglas de negocio | Más código y tests; las fechas históricas exigen escrituras nativas o quedan todas en el día actual | Complejidad innecesaria |
| `data.sql` de Spring Boot | Sencillo | Orden ambiguo frente a Liquibase, sin registro de aplicación ni idempotencia | No convive bien con el esquema versionado |
| SQL manual (`psql`) | Cero configuración | Sin versionado, sin orden, error humano y no reproducible | No escala |
| Changelog dev + seed (elegida) | Reproducible, aislado por perfil y verificado por un test | Para recargar el seed hay que recrear el volumen | — |

## Consecuencias

- **Positivas:** cualquier persona arranca con un catálogo, stock e histórico realistas; el seed
  queda versionado y un test de integración valida sus invariantes.
- **Negativas / deuda asumida:**
  - Recargar el seed exige `make seed`, que **borra el volumen** de desarrollo. No es aditivo.
  - El seed no se aplica si la base ya tiene catálogo; el changeset queda `MARK_RAN`.
  - Si cambia el esquema, el SQL del seed debe actualizarse en el mismo cambio.
  - Los productos sembrados no tienen imágenes reales.
- **Neutras:** los tests y la producción no cambian; el seed solo existe en el classpath del JAR y
  nunca se aplica sin el changelog dev.

## Referencias

- `src/main/resources/db/changelog/db.changelog-dev.yaml`
- `src/main/resources/db/changelog/seed/V20261201003__seed_dev_data.sql`
- [`../testing.md`](../backend/testing.md) — `DevSeedChangelogIntegrationTest`
- [`../deployment.md`](../operations/deployment.md) — producción usa solo el changelog maestro
