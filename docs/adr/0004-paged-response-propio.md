# ADR-0004: `PagedResponse` propio en vez de `Page` de Spring

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** `common/response/PagedResponse.java`, [`../backend.md`](../backend/README.md), [`../frontend.md`](../frontend/README.md)

## Contexto

Todos los listados paginados de la API debían devolver un contrato estable y pequeño, consumido por
tablas de la SPA que guardan estado en la URL. Spring Data ofrece `Page<T>`, pero serializarlo
expone la estructura interna de Spring.

## Decisión

«Los listados devuelven `PagedResponse<T>` con exactamente seis campos: `items`, `currentPage`,
`pageSize`, `totalElements`, `totalPages` e `isLast`.»

`Page<T>` se usa dentro del backend y se mapea a `PagedResponse` en el borde (servicio o
controlador). `isLast` se serializa explícitamente con `@JsonProperty("isLast")` para no perderlo por
la convención de getters de Jackson.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Devolver `Page<T>` | Cero mapeo | Expone `content`, `pageable`, `sort`, `first`, `numberOfElements`…; contrato grande y atado a Spring | El cliente no necesita nada de eso y el contrato se vuelve inestable |
| `Slice<T>` | Más barato (sin `count`) | Sin total de elementos ni páginas | La UI necesita `totalPages` para la tabla |
| Envelope genérico con `data` + `meta` | Flexible | Anidamiento extra y otro formato que mantener | `PagedResponse` ya es explícito |
| `PagedResponse` (elegida) | Contrato mínimo, estable y tipado en el frontend | Hay que mapear en cada listado | — |

## Consecuencias

- **Positivas:** el frontend tiene un único tipo de paginación; el payload no arrastra metadatos de
  Spring; cambiar la implementación interna no rompe el contrato.
- **Negativas / deuda asumida:**
  - Cada listado nuevo debe mapear de `Page` a `PagedResponse` (no devolver `Page` «porque
    funciona»).
  - El README y [`../api-conventions.md`](../backend/api-conventions.md) muestran en algún punto
    `content/page/size/last`: está obsoleto, manda el código.
  - El índice de página es **base 1** (`currentPage`), igual que el parámetro `page` de la API:
    `PagedResponse` hace `page.getNumber() + 1`. El frontend debe respetarlo al sincronizar la URL.
- **Neutras:** el tamaño de página y el orden se negocian por query params, no forman parte del
  envelope.

## Referencias

- [`../backend.md` → Listados paginados](../backend/README.md)
- [`../frontend.md` → Patrón obligatorio de tablas](../frontend/README.md)
- [`AGENTS.md` → Trampa 14](../../AGENTS.md)
