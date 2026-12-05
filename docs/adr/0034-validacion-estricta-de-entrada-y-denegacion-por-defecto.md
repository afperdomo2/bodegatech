# ADR-0034: Validación estricta de entrada y denegación por defecto

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0020 (autorización por endpoint), ADR-0031 (límite de body y timeouts), [`backend/README.md`](../backend/README.md), [`backend/api-conventions.md`](../backend/api-conventions.md)

## Contexto

Bean Validation ya cubría los campos obligatorios y los rangos numéricos, y la paginación
rechazaba `page`, `size`, `sortBy`, `direction` y `days` inválidos. Quedaban tres huecos:

- Muchos campos de texto no tenían `@Size`: el límite real lo ponía la columna de PostgreSQL, así
  que un valor demasiado largo acababa en un 500 en lugar de un 400.
- Las listas de entrada (`fileNames`, `items`, `details`) no tenían tope.
- Jackson 3 ignora por defecto las propiedades desconocidas: un typo como `salePrie` pasaba en
  silencio como si el campo no se hubiera enviado.

Además, la cadena de seguridad terminaba en `anyRequest().permitAll()`: cualquier ruta fuera de
`/api/**` que no estuviera en la lista blanca quedaba servida por defecto. El resto de controles
(autenticación, CSRF, rate limiting, límite de body, idempotencia) ya estaban implementados.

Las restricciones eran: no añadir dependencias, mantener el contrato de errores RFC 9457 y no
introducir variables de entorno para valores que no cambian entre entornos.

## Decisión

«La API valida el cuerpo contra un contrato cerrado y solo sirve las rutas de una lista blanca;
todo lo demás es 400 o 403.»

Concretamente:

- **Longitudes y listas:** cada campo de texto de los DTOs de entrada lleva `@Size` alineado con su
  columna (`VARCHAR(n)`) o con un límite de negocio si es `TEXT`. Las listas llevan
  `@Size(max = ...)` (20 imágenes, 100 detalles). Los `BigDecimal` monetarios y las cantidades
  llevan `@Digits(integer = 15, fraction = 4)` para respetar `NUMERIC(19,4)`.
- **Búsqueda `q`:** máximo 200 caracteres, validado en `TextSearch.pattern` (un solo punto para
  todos los listados) y devuelto como 400 con `errors.q`.
- **Campos desconocidos:** `spring.jackson.deserialization.fail-on-unknown-properties: true`.
  `GlobalExceptionHandler` traduce `UnrecognizedPropertyException` a 400 con
  `errors.<campo> = "Campo desconocido..."`.
- **Deny by default:** `SecurityConfig` termina en `anyRequest().denyAll()`. La lista blanca
  explícita es `/error`, login/registro, el callback interno, `/actuator/**` (vive en el puerto de
  management), Swagger/OpenAPI y `/demo/**` (solo existe en el perfil `dev`).

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener solo Bean Validation básica | Cero cambios | El exceso de longitud sigue siendo 500 y los typos pasan | No cumple «rechazar por defecto» |
| Aceptar campos desconocidos y registrar un warning | No rompe clientes viejos | El error sigue pasando silenciosamente; no hay 400 | Un contrato cerrado detecta antes los fallos del cliente |
| Validar `q` en cada controlador | Mensaje específico por endpoint | Siete copias de la misma regla | `TextSearch.pattern` ya es el punto común |
| `anyRequest().authenticated()` en vez de `denyAll()` | Menos cambios | Cualquier ruta nueva deja de estar cerrada por defecto | Denegar es el comportamiento seguro por defecto |
| Poner los límites en el proxy | Descarga el trabajo del backend | El backend sigue aceptando cuerpos inválidos si se expone directo | Defensa en profundidad |

## Consecuencias

- **Positivas:** los errores de longitud, listas y campos desconocidos son 400 con
  `errors.<campo>`; ya no dependen de PostgreSQL. Las rutas nuevas nacen cerradas y hay que
  añadirlas expresamente a la lista blanca.
- **Negativas / deuda asumida:** un cliente que enviaba campos extra (por ejemplo, un typo o un
  campo de otra versión) ahora recibe 400; hay que auditar a los consumidores al desplegar. El
  `@Pattern` del código de bodega también rechaza valores que antes se aceptaban (espacios u otros
  caracteres). `/actuator/**` queda permitido en la cadena principal porque los endpoints solo
  existen en el puerto de management; si algún día se publican en el puerto de la API, habrá que
  revisarlo.
- **Neutras:** las reglas son constantes de código/configuración, no variables de entorno.

## Referencias

- [`docs/backend/README.md`](../backend/README.md) → **Validaciones — Regla DTO vs Servicio**
- [`docs/backend/api-conventions.md`](../backend/api-conventions.md) → **Paginación** y **Errores de validación**
- [`docs/backend/testing.md`](../backend/testing.md) → suites de contrato que cubren longitudes y campos desconocidos
