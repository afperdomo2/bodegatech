# ADR-0033: Idempotencia en POST con tabla de claves

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0031](0031-limite-de-body-y-timeouts-de-peticion.md) (timeouts que provocan reintentos), [ADR-0032](0032-rate-limiting-y-proteccion-de-fuerza-bruta.md) (filtro en la cadena de seguridad)

## Contexto

Un `POST` no es idempotente por definición: si la respuesta se pierde (timeout, red
móvil, proxy) y el cliente reintenta, el servidor ejecuta el efecto dos veces. En
BodegaTech el caso caro es `POST /api/movements`: un reintento crea un segundo
movimiento y vuelve a sumar o restar stock. `inventory_movements.reference_document`
no es único y dos salidas legítimas e idénticas deben poder existir, así que los
datos del cuerpo no permiten distinguir un reintento de una operación nueva.

El cliente tampoco puede saber si la primera petición llegó: el `requestId`
(`X-Request-Id`) solo correlaciona logs y el Javadoc del filtro ya advierte que no
evita duplicados.

## Decisión

«El cliente envía una cabecera `Idempotency-Key` (UUID v4 por intención) y el backend
la guarda junto a la respuesta en la tabla `idempotency_keys`; un reintento con la
misma clave y el mismo cuerpo devuelve la respuesta original sin volver a ejecutar el
efecto.»

- La clave vive en una tabla independiente y transversal (`common/idempotency`), no en
  cada tabla de dominio: se escribe una vez y cualquier POST se cubre sin tocar su
  servicio.
- Alcance de la clave: `(user_id, method, path, idempotency_key)`. Incluye método y
  ruta para que una clave reutilizada por error en otro endpoint no devuelva la
  respuesta equivocada.
- `request_hash` = SHA-256 de método + ruta + cuerpo. La misma clave con otro cuerpo es
  una operación nueva: responde `409` en vez de repetir una respuesta que no
  corresponde.
- Estados: `PROCESSING` (ejecutando), `COMPLETED` (respuesta guardada), `FAILED` (el
  servidor falló y el cliente puede reintentar). `COMPLETED` caduca a las 24 h;
  `PROCESSING`/`FAILED`, a los 5 min.
- La cabecera es **obligatoria** en `POST /api/movements`; si falta o no cumple
  `[A-Za-z0-9._-]{1,64}` responde `400` RFC 9457 con `errors["Idempotency-Key"]`.
- No hay interruptor de configuración: el mecanismo siempre está activo. TTL, ventana
  de `processing` y rutas obligatorias son constantes en código, no variables de
  entorno. Desactivar la idempotencia duplicaría stock (y en el futuro, pagos) sin que
  nadie lo notase; un kill switch ahí es un riesgo, no una válvula.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Columna `idempotency_key` en cada tabla de dominio | Atómica con el insert; sin estado `PROCESSING`; 1 migración y ~15 líneas | Se repite el patrón en cada endpoint; no repite la respuesta exacta; la tabla de pagos necesitaría su propia copia | Se eligió la tabla por el requisito de replicabilidad: el siguiente formulario no toca backend |
| Caché en memoria (Caffeine) | Sin tabla ni migración | Se pierde al reiniciar y no funciona con más de una instancia | No sirve para un dato que protege dinero |
| `UNIQUE` sobre los datos de negocio (`type`, `warehouse`, `reference_document`) | Sin código | Bloquea operaciones legítimas idénticas y no cubre `addDetails` | Falso positivo frecuente |
| Reintento manual y documentado | Cero código | Deja el riesgo abierto | El objetivo es eliminar el duplicado |

## Consecuencias

- **Positivas:** reintentar es seguro; la garantía es de base de datos y aguanta
  concurrencia y varias instancias; adoptarlo en un formulario nuevo son tres líneas
  (cabecera en el service, clave en el state service, nada en backend).
- **Negativas / deuda asumida:** si el proceso muere entre el commit del negocio y el
  marcado `COMPLETED`, la fila queda `PROCESSING` hasta `expires_at` (5 minutos); un
  reintento en esa ventana recibe `409`. Es la contrapartida de no compartir la
  transacción con el controlador. La tabla crece con cada POST y depende del job diario
  de purga.
- **Neutras:** el `request_hash` no compara el cuerpo semánticamente: dos JSON
  equivalentes con distinto orden de claves son reintentos distintos (`409`). La SPA
  reenvía el mismo objeto, así que no ocurre en el flujo real.
- **Regla al tocar esta área:** el frontend conserva la clave mientras el cuerpo no
  cambie y la descarta tras un `2xx`. Si se añade un formulario nuevo, generar la clave
  en el state service (no en el interceptor) y enviarla en la cabecera.

## Referencias

- `common/idempotency/IdempotencyFilter.java`, `IdempotencyKeys.java`,
  `IdempotencyCleanupJob.java`.
- `docs/backend/api-conventions.md` → **Idempotencia en POST**.
- `src/main/resources/db/changelog/V20261204001__create_idempotency_keys.sql`.
