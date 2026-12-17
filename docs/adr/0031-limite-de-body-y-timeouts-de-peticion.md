# ADR-0031: Límite de body y timeouts de petición

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0003 (subida directa a S3), ADR-0015 (endurecimiento del arranque), [`architecture.md`](../architecture.md) → **Límites y timeouts**

## Contexto

La API aceptaba cualquier tamaño de cuerpo JSON y no tenía un techo de duración por petición.
Tomcat limita por defecto los formularios (`max-http-form-post-size`, 2 MB) y el body que
descarta al responder antes (`max-swallow-size`), pero **no** limita un `@RequestBody` JSON: Spring
lo deserializa completo en memoria. Con 21 endpoints que reciben JSON, un cuerpo gigante podía
agotar el heap o retener un hilo de trabajo.

Los únicos timeouts existentes eran el de apagado ordenado (30 s), el de sesión (8 h) y el de
**adquisición** de conexión de Hikari (30 s). Ninguno limita una query lenta ni una petición que
progresa despacio: un hilo de Tomcat y una conexión del pool podían quedar ocupados
indefinidamente. Las subidas de imágenes no pasan por el backend (van a S3 con URL prefirmada),
así que el riesgo real era el JSON, no el multipart.

Las restricciones eran: no añadir dependencias, mantener el contrato de errores RFC 9457 y no
introducir variables de entorno para valores que no cambian entre entornos.

## Decisión

«La API corta el cuerpo que supera 1 MB y pone techo a la espera de conexión, a la query JPA y a
la llamada a S3; los valores son constantes de configuración, no variables de entorno.»

Concretamente:

- `RequestBodyLimitFilter` (orden `HIGHEST_PRECEDENCE + 10`, después de `RequestIdFilter` y
  **antes** de Spring Security) compara `Content-Length` y, si no hay longitud declarada, envuelve
  el flujo de entrada y cuenta los bytes leídos. Al superar 1 MB responde **413**
  `.../errors/payload-too-large` en formato `ProblemDetail`.
- El límite corre antes de seguridad a propósito: login y registro son públicos y son el punto
  más expuesto.
- `GlobalExceptionHandler` traduce `PayloadTooLargeException` y también la detecta cuando Jackson
  la envuelve en `HttpMessageNotReadableException` (no se confunde con un JSON malformado).
- Tomcat: `connection-timeout: 20s`, `keep-alive-timeout: 15s`, `max-connections: 1000`,
  `accept-count: 100`, `max-swallow-size: 1MB` y `max-http-form-post-size: 1MB`.
- JPA: `jakarta.persistence.query.timeout: 5000` (5 s por consulta; no afecta a Liquibase).
- S3: `apiCallTimeout` de 10 s y `apiCallAttemptTimeout` de 5 s en `S3Client`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Confiar en los defaults de Tomcat | Cero cambios | No limitan JSON; 60 s de espera y 8192 conexiones | No resuelve el problema real |
| Limitar en el proxy/WAF (Cloudflare, ALB) | Descarga el trabajo del backend | Depende de una capa que hoy no existe en todos los entornos; el backend seguiría inseguro si se expone directo | Defensa en profundidad: el backend debe protegerse solo |
| Un `HandlerInterceptor` en vez de un filtro | Menos piezas | Corre después de seguridad y no cubre lecturas fuera de MVC | El filtro corta antes y también el flujo `chunked` |
| Rechazar solo por `Content-Length` | Más simple | `Transfer-Encoding: chunked` lo evade | Se añadió el flujo limitado |
| Hacer los valores variables de entorno | Ajuste por entorno | No cambian entre dev/staging/prod; serían ruido y obligarían a justificar cada una | Constantes en `application.yml` |

## Consecuencias

- **Positivas:** un cuerpo enorme o una query/S3 lento ya no agotan hilos ni conexiones; el
  error es explícito (413/504/500 controlado) y mantiene el contrato RFC 9457. El límite es
  visible en tests unitarios y de contrato.
- **Negativas / deuda asumida:** 1 MB es un techo deliberado; un endpoint futuro que necesite
  cuerpos mayores tendrá que usar subida directa o subir el límite con un ADR. El timeout de 5 s
  por query puede quedarse corto si crece el volumen de reportes: habrá que medirlo antes de
  ampliarlo. El timeout total de una petición HTTP no está acotado; se acota por piezas
  (conexión, query, S3).
- **Neutras:** no hay variables de entorno nuevas ni cambios en `.env.example`; los perfiles
  heredan los mismos valores.

## Referencias

- [`docs/architecture.md`](../architecture.md) → **Límites y timeouts**
- [`docs/backend/api-conventions.md`](../backend/api-conventions.md) → **Cuerpo demasiado grande (413)**
- [`docs/backend/testing.md`](../backend/testing.md) → `RequestBodyLimitFilterTest` y `RequestBodyLimitApiContractTest`
