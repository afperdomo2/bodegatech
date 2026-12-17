# ADR-0014: Endpoint agregado de reportes

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0004](0004-paged-response-propio.md), [ADR-0005](0005-prefijo-api-explicito-sin-context-path.md), [ADR-0013](0013-endpoint-agregado-de-dashboard.md)

## Contexto

La página de reportes mostraba KPIs, una serie de entradas/salidas y un ranking de productos con
datos inventados. Los botones de periodo (7/30/90 días) solo cambiaban el estilo del botón: no
recargaban nada. Ningún endpoint existente podía alimentar la pantalla:

- `GET /api/movements` pagina, pero no filtra por fecha ni por tipo, así que agregar un trimestre
  desde el cliente exigiría descargar cientos de páginas.
- `GET /api/inventories/stats` solo devuelve totales actuales.
- `GET /api/dashboard/summary` cubre el día a día, no el análisis por periodo ni el ranking.

Además, el sistema **no guarda snapshots históricos de stock**: solo el stock actual y las líneas
de movimiento con `previous_stock`/`current_stock`.

## Decisión

«La página de reportes consume un único `GET /api/reports/summary?days=30`, servido por un módulo
`report` de solo lectura que compara el periodo con el anterior mediante agregaciones SQL.»

Definiciones fijadas para que las cifras sean reproducibles:

| Indicador | Definición |
|---|---|
| Volumen de salidas | Unidades de líneas de movimiento cuyo tipo resta stock (venta, traslado de salida, ajuste negativo) |
| Tendencia | Variación porcentual frente al periodo anterior de igual duración |
| Rotación del periodo | Salidas del periodo ÷ stock total actual (aproximación, ver consecuencias) |
| Rupturas de stock | Productos distintos que quedaron con `current_stock <= 0` en alguna línea del periodo |

La serie se agrupa por día si el periodo es de 7 días o menos, y por semana (lunes) si es mayor.
El ranking devuelve cinco productos y marca la tendencia con un umbral de ±10 % (por debajo es
`FLAT`). El rango se acota a 1–365 días en el controlador.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Agregar en el cliente desde `/api/movements` | Cero backend | Paginación sin filtros de fecha/tipo; cientos de peticiones y lógica de negocio en la SPA | No es viable |
| Reutilizar el endpoint del dashboard | Menos código | Mezcla resumen diario con análisis por periodo; el ranking y las rupturas no encajan | Contratos distintos |
| Snapshots diarios de inventario | Rotación exacta y comparaciones históricas | Tabla nueva, job programado y migración de datos para un beneficio que hoy no se paga | Sobreingeniería por ahora |

## Consecuencias

- **Positivas:** los filtros de periodo funcionan de verdad, las tres cifras salen de la misma
  lectura y el ranking muestra nombre y unidades reales.
- **Negativas / deuda asumida:** la rotación es una aproximación (salidas del periodo sobre stock
  actual); con periodos largos tiende a inflarse. Para hacerla exacta hace falta histórico de
  stock, que sería un ADR propio.
- **Neutras:** comparte con el dashboard `TrendCalculator` para la variación porcentual y reutiliza
  el índice `idx_inventory_movements_created_at`. No añade tablas ni migraciones.

## Referencias

- `module/report/` (controller, service, repository y DTOs).
- [`docs/architecture.md`](../architecture.md) — tabla de endpoints.
- [`docs/backend/testing.md`](../backend/testing.md) — suites `ReportServiceTest`, `ReportApiContractTest` y
  `ReportRepositoryTest`.
