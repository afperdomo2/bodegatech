# ADR-0001: Errores con RFC 9457 `ProblemDetail` en vez de envelope

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [`../api-conventions.md`](../backend/api-conventions.md), `common/exception/GlobalExceptionHandler.java`

## Contexto

La API necesitaba un contrato de errores estable para la SPA Angular y para consumidores externos.
El proyecto venía usando un envelope `ApiResponse<T>` con `success`, `message` y `data` para las
respuestas correctas. Había que decidir si los errores seguían el mismo envelope o usaban el
estándar HTTP.

Restricciones relevantes:

- Spring Boot 4 incluye soporte nativo de `ProblemDetail` (RFC 9457).
- El frontend necesita distinguir validación (400), recurso inexistente (404) y conflicto de
  negocio (409) sin parsear mensajes de texto.
- El envelope propio obligaba a inventar un código de error dentro de `body` y a mantener dos
  formatos distintos igualmente.

## Decisión

«Los errores se devuelven como `application/problem+json` con `ProblemDetail` (RFC 9457). El
envelope `ApiResponse<T>` queda reservado para respuestas 2xx.»

Consecuencias de implementación:

- Validación → **400** con la lista de campos en la propiedad `errors`.
- Regla de negocio → **409** vía `BusinessException`.
- Recurso inexistente → **404**; error inesperado → **500**.
- `GlobalExceptionHandler` no debe capturar las excepciones de SpringDoc; si lo hace, Swagger UI
  deja de responder.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Envelope `success:false` para todo | Un solo formato; el cliente siempre lee igual | Reimplementa HTTP; difícil de tipar; no estándar | Duplicaba información y obligaba a mantener códigos propios |
| DTO de error propio | Control total del payload | Otro contrato que versionar y documentar | `ProblemDetail` ya cubre el caso |
| `ProblemDetail` (elegida) | Estándar, extensible por propiedades, soporte nativo de Spring | Conviven dos formatos (envelope en 2xx, problem en errores) | — |

## Consecuencias

- **Positivas:** errores interoperables y autodescriptivos; el cliente usa el status HTTP como
  fuente de verdad; menos código propio de serialización.
- **Negativas / deuda asumida:**
  - El cliente convive con dos formatos: envelope en 2xx y `ProblemDetail` en errores.
  - [`../api-conventions.md`](../backend/api-conventions.md) sigue describiendo `success:false` y **422**:
    está obsoleto y manda el código.
  - El Javadoc de `BusinessException` documenta 422, pero el handler responde **409**.
- **Neutras:** cualquier propiedad extra (`field`, `errors`, `timestamp`) debe documentarse en el
  handler, no en cada controlador.

### Decisión relacionada: `@Version` en `BaseEntity`

Se añadió `@Version` para detectar ediciones concurrentes (optimistic locking). Su consecuencia
abierta es de mapeo de errores: un conflicto de versión lanza `OptimisticLockException` y hoy
termina en **500** `internal-error` en lugar de **409**. Es deuda conocida, no una decisión
pendiente.

## Referencias

- [RFC 9457 — Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457)
- [`../architecture.md` → Contratos de la API](../architecture.md#-contratos-de-la-api)
