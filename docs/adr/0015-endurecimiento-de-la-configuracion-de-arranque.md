# ADR-0015: Endurecimiento de la configuración de arranque

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0002 (Liquibase + `ddl-auto: validate`), ADR-0010 (sesión `HttpOnly`), [`operations/deployment.md`](../operations/deployment.md)

## Contexto

La configuración ya se resolvía por variables de entorno, pero tres valores por defecto del
artefacto podían producir un entorno inseguro sin que nadie se diera cuenta:

1. `application.yml` activaba el perfil `dev` de forma predeterminada. Si un despliegue olvidaba
   `SPRING_PROFILES_ACTIVE` y además definía `DB_HOST`/`DB_PORT`/`DB_NAME`, arrancaba con cookies
   sin `Secure`, registro público abierto y SQL en logs.
2. `API_KEY` admitía cadena vacía. Con `API_KEY=` el callback interno de Lambda comparaba contra
   `""`, así que un header `X-Internal-Api-Key` vacío pasaba la validación. Además la comparación
   con `String.equals` filtraba la longitud de la clave por tiempo de respuesta.
3. Las credenciales de AWS se construían siempre como claves estáticas, incluso vacías. En AWS eso
   impide usar el rol IAM de la instancia y obliga a repartir secretos de larga duración.

## Decisión

«El artefacto no elige perfil ni acepta secretos vacíos: el entorno decide y la aplicación falla al
arrancar si la configuración no es explícita y segura.»

Concretamente:

- `application.yml` deja de fijar `spring.profiles.active`. El perfil se activa con
  `SPRING_PROFILES_ACTIVE`; la tarea `bootRun` y `.vscode/launch.json` añaden `dev` solo para el
  flujo local, respetando cualquier perfil pedido explícitamente.
- `ApiKeyInterceptor` valida en `@PostConstruct` que `API_KEY` no sea nula ni vacía y compara con
  `MessageDigest.isEqual`.
- `AwsS3Config` usa credenciales estáticas solo si existen ambas claves; en caso contrario usa
  `DefaultCredentialsProvider` (rol IAM, ECS/EKS, perfil local o variables estándar).

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener `dev` por defecto y añadir un guard que detecte producción | Cero cambios en el flujo local | El guard depende de heurísticas (`DB_URL`, `.env`) y puede equivocarse | La causa es el valor por defecto; se elimina en vez de compensarlo |
| Hacer obligatorio `spring.config.import: file:./.env` en `dev` | Falla en producción si falta `.env` | Rompe CI y los slices `@WebMvcTest`, que no tienen `.env` | El perfil ya no se hereda, así que no hace falta |
| Validar `API_KEY` en `SecurityConfig` | Centraliza la seguridad | Reparte la misma regla en dos clases | El interceptor es el único consumidor de la clave |
| Añadir `@Validated`/`@NotBlank` a una `@ConfigurationProperties` de seguridad | Tipado y validación declarativa | Introduce una clase nueva para un solo campo | Sobredimensionado para una clave |
| Seguir usando claves estáticas de AWS | Funciona en cualquier entorno | Secretos de larga duración y rotación manual | El rol IAM es el mecanismo nativo |

## Consecuencias

- **Positivas:** un despliegue mal configurado falla al arrancar en vez de quedar inseguro; el
  callback interno no se puede abrir con una clave vacía; en AWS no hacen falta claves estáticas.
- **Negativas / deuda asumida:** ejecutar el JAR sin `SPRING_PROFILES_ACTIVE` ya no arranca. Los
  comandos documentados (`./gradlew bootRun`, `make backend`, la configuración de VSCode) siguen
  funcionando porque activan `dev`.
- **Neutras:** `application-test.yml` mantiene su propia `API_KEY` de test; los slices
  `@WebMvcTest` siguen pasando `app.api-key` explícitamente.

<!-- Incluye lo que hay que recordar al tocar esta área: requisitos, límites conocidos, trabajo pendiente. -->

## Referencias

- [The Twelve-Factor App — III. Config](https://12factor.net/config)
- [`../../docs/operations/deployment.md`](../operations/deployment.md) — variables obligatorias por perfil
- [`../../.env.example`](../../.env.example) — contrato de configuración local
