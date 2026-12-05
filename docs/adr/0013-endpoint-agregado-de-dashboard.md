# ADR-0013: Endpoint agregado de dashboard

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0004](0004-paged-response-propio.md), [ADR-0005](0005-prefijo-api-explicito-sin-context-path.md), [ADR-0001](0001-errores-rfc-9457.md)

## Contexto

El dashboard de la SPA mostraba cifras inventadas en el cliente. Para usar datos reales hacían
falta cuatro agregados que ningún endpoint existente devolvía: valor del inventario a costo,
conteo de stock bajo, bodegas por estado y unidades movidas por día con la actividad reciente.

Las alternativas eran componer la pantalla desde listados existentes (`/api/inventories/stats`,
`/api/movements`) o exponer un resumen propio. El gráfico semanal de unidades por día no se puede
calcular de forma razonable en el navegador: exigiría descargar y agregar cientos de movimientos
para pintar siete barras.

## Decisión

«El dashboard consume un único `GET /api/dashboard/summary`, servido por un módulo `dashboard`
de solo lectura que ejecuta agregaciones SQL sobre inventario, movimientos y bodegas.»

El módulo no tiene CRUD ni entidad propia: solo `controller`, `service`, `dto/response` y un
`DashboardRepository` que concentra las consultas nativas. Los alias de las consultas van entre
comillas para conservar el camelCase de PostgreSQL. La serie rellena con ceros los días sin
movimientos y la variación de hoy frente a ayer se calcula en el servicio.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Componer desde endpoints existentes | Cero cambios de backend | 3–5 peticiones; la serie semanal exige descargar y agregar cientos de movimientos | No escala y duplica lógica de agregación en el cliente |
| Endpoint solo para el gráfico | Reutiliza listados y stats | Dos fuentes de verdad para los mismos números | La pantalla depende de datos que cambian entre peticiones |
| Vista materializada o tabla de resumen | Lecturas muy baratas | Refresco, migraciones y consistencia diferida para un volumen pequeño | Complejidad prematura |

## Consecuencias

- **Positivas:** un solo viaje por recarga, gráfico calculado en PostgreSQL y contrato estable y
  documentado en Swagger. Las cifras comparten el mismo instante de lectura.
- **Negativas / deuda asumida:** el módulo toca tablas de varios dominios y hay que mantener sus
  consultas si cambia el esquema. La clasificación entrada/salida se replica en SQL; para evitar
  divergencias se alimenta desde `MovementType.isStockIncrease`.
- **Neutras:** requiere el índice `idx_inventory_movements_created_at`; el parámetro `days` se
  acota a 1–90 en el controlador. No hay caché: si el coste crece, se añade después.

## Referencias

- `module/dashboard/` (controller, service, repository y DTOs).
- Migración `V20261201001__add_idx_inventory_movements_created_at.sql`.
- [`docs/backend/database.md`](../backend/database.md) — índices y reglas del modelo.
- [`docs/backend/testing.md`](../backend/testing.md) — suites `DashboardServiceTest`, `DashboardApiContractTest` y
  `DashboardRepositoryTest`.
