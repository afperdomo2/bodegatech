# ADR-0006: Testcontainers con PostgreSQL real para tests de integración

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [`../testing.md`](../backend/testing.md), [`../deployment.md`](../operations/deployment.md), `.github/workflows/backend-ci.yml`

## Contexto

El modelo usa características específicas de PostgreSQL (tipos, constraints, índices, JSONB en
algunos puntos) y el esquema lo aplica Liquibase. Los tests de repositorio y de persistencia debían
detectar divergencias entre entidades, migraciones y queries reales, no solo la lógica Java.

## Decisión

«Los tests de integración levantan un PostgreSQL 16 real con Testcontainers. No se usa H2 ni mocks
de repositorio para probar persistencia.»

Consecuencias operativas:

- Docker es requisito para ejecutar la suite de integración.
- El esquema de test se crea con las mismas migraciones Liquibase que producción.
- En CI se usa el Docker del runner de GitHub Actions.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| H2 en modo PostgreSQL | Rápido, sin Docker | Dialecto distinto; no reproduce constraints, tipos ni SQL real | Un test verde en H2 puede fallar en producción |
| PostgreSQL embebido (Zonky) | Sin contenedor externo | Menos mantenido; versión del binario atada a la librería | Testcontainers es el estándar y usa la imagen oficial |
| Mocks de repositorio | Unitarios muy rápidos | No prueban queries, mapeo ni migraciones | Los `*RepositoryTest` perderían su propósito |
| Testcontainers (elegida) | Fidelidad total; misma imagen y migraciones | Requiere Docker; arranque más lento | — |

## Consecuencias

- **Positivas:** los tests de persistencia detectan SQL inválido, constraints y problemas de
  migración antes de producción; el esquema de test es el real.
- **Negativas / deuda asumida:**
  - `./gradlew test` falla si Docker no está corriendo, con un **error de conexión**, no de
    compilación. Es la causa de fallo más confundible del proyecto.
  - La suite es más lenta que unos unitarios puros; se compensa separando unitarios, contrato HTTP
    y persistencia.
  - Consume recursos en máquinas modestas y en CI.
- **Neutras:** los tests unitarios de servicio y los de contrato (`@WebMvcTest`) no necesitan Docker.

## Referencias

- [`../testing.md`](../backend/testing.md)
- [`../deployment.md` → CI](../operations/deployment.md)
- [`AGENTS.md` → Trampa 8](../../AGENTS.md)
