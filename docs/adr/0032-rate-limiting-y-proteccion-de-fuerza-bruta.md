# ADR-0032: Rate limiting y protección de fuerza bruta en autenticación

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0010](0010-autenticacion-con-sesion-http-only.md),
  [ADR-0016](0016-configuracion-runtime-del-frontend-y-validacion-estricta-en-prod.md),
  [ADR-0031](0031-limite-de-body-y-timeouts-de-peticion.md)

## Contexto

Los endpoints `POST /api/auth/login` y `POST /api/auth/register` son públicos y no
tenían límite de peticiones. La única fricción era el coste de BCrypt, insuficiente
frente a un ataque de diccionario: no había contador de fallos por cuenta ni límite
por IP, y un atacante podía probar credenciales indefinidamente rotando direcciones.
ADR-0010 ya reconocía la ausencia de rate limiting como deuda.

Un límite solo por IP no cubre el ataque lento y distribuido contra **una** cuenta;
un bloqueo permanente por cuenta, en cambio, se convierte en un DoS dirigido contra
usuarios legítimos. El despliegue actual es una sola instancia detrás de un túnel,
sin almacén compartido como Redis.

## Decisión

«Añadimos dos capas complementarias en memoria: un límite por IP en login/registro
con Bucket4j, y un contador de fallos por cuenta con bloqueo temporal y progresivo.
Ambas responden 429 en RFC 9457 con `Retry-After`.»

- `RateLimitFilter` (dentro de la cadena de Spring Security, después de CORS) limita
  `POST /api/auth/login` y `POST /api/auth/register` por IP y por ruta.
- `LoginThrottleService` cuenta solo los fallos de credenciales por email; un login
  correcto borra el contador. La espera se calcula con un token bucket que se
  rellena de forma gradual, no con un bloqueo fijo.
- Los umbrales viven en `app.rate-limit.*` y `app.auth.*` y se exponen como
  variables de entorno porque cambian entre entornos.
- La IP del cliente se toma de un header dedicado del proxy de borde
  (`RATE_LIMIT_CLIENT_IP_HEADER`, en producción `CF-Connecting-IP`); en local se usa
  la IP del socket.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Contadores en PostgreSQL | Persistencia y estado compartido | Escritura por intento fallido, migración Liquibase, más superficie de ataque en la BD | El despliegue es de una instancia; se puede migrar después sin cambiar el contrato |
| Redis | Estado compartido y multi-instancia real | Infraestructura y operación nuevas para una necesidad que hoy no existe | Se pospone hasta escalar horizontalmente |
| Solo límite por IP | Sencillo | Evadible con botnets; no frena el ataque a una cuenta concreta | No cubre el riesgo principal |
| Solo bloqueo por cuenta | Frena el ataque dirigido | No protege el volumen ni el registro masivo; el bloqueo fijo es un DoS | Se combinan ambas capas |
| Bloqueo permanente de la cuenta | Máxima fricción al atacante | Deja la cuenta inutilizable sin intervención | El bloqueo debe ser temporal y auto-recuperable |

## Consecuencias

- **Positivas:** login y registro dejan de aceptar volumen ilimitado; el ataque
  dirigido a una cuenta se frena aunque cambie de IP; el 429 es un contrato claro
  para la SPA y para los tests; el límite se puede desactivar sin desplegar.
- **Negativas / deuda asumida:** el estado es **por instancia** y se pierde al
  reiniciar. Con varias instancias, cada una aplica su propio límite y el contador
  por cuenta no se comparte; habrá que moverlo a Redis o a BD. Los buckets en
  memoria están acotados (10 000 entradas con expiración), así que un ataque masivo
  desde muchas IP/emails puede desalojar contadores antiguos. No sustituye a MFA,
  CAPTCHA ni a una política de contraseñas fuerte.
- **Neutras:** el bloqueo por cuenta responde 429 y revela que el email existe; el
  registro ya lo revela con su 409, así que no se considera una fuga nueva. El
  header de IP debe estar garantizado por el proxy: no se acepta `X-Forwarded-For`
  genérico para no confiar en un valor falsificable.

## Referencias

- Bucket4j: <https://bucket4j.com/>
- Cloudflare `CF-Connecting-IP`: <https://developers.cloudflare.com/fundamentals/reference/http-headers/>
- OWASP, *Credential Stuffing Prevention*: <https://cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html>
- Implementación: `config/RateLimitFilter`, `config/RateLimitProperties`,
  `config/ClientIpResolver`, `module/auth/service/LoginThrottleService`.
