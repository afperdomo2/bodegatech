# Backend — BodegaTech

> [← Documentación](../README.md) · [Frontend](../frontend/README.md) · [Operaciones](../operations/deployment.md)

> **Skills requeridas para trabajo en Backend:**
> Antes de generar código Java o Spring Boot, cargar con la herramienta `skill`:
> - `java-springboot` — para servicios, controladores, entidades, configuración
> - `postgresql-optimization` — para entidades JPA, índices, tipos de columna, queries

## Comandos esenciales

```bash
# Prerequisito siempre: base de datos corriendo
docker compose -f compose.dev.yml up -d

# Build sin tests
./gradlew clean build -x test

# Desarrollo
./gradlew bootRun

# Tests con cobertura JaCoCo
./gradlew test jacocoTestReport
# Reporte → build/reports/jacoco/test/html/index.html
```

## Logs con color en desarrollo

`application-dev.yml` fuerza `spring.output.ansi.enabled: always` porque `bootRun` ejecuta la app con stdout por tubería: `System.console()` es `null` y la detección de ANSI de Spring Boot apagaría los colores. Solo aplica al perfil `dev`; en `prod` los logs van a contenedor/archivo y los escapes ANSI estorban.

El perfil `dev` toma el patrón con color de `logback-spring.xml`, que registra `%levelColor` (`common/logging/LevelColorConverter`). El resto de perfiles usan el appender por defecto de Spring Boot, sin color.

| Nivel | Color (SGR) |
|---|---|
| ERROR | rojo brillante en negrita (`1;91`) |
| WARN | amarillo brillante (`93`) |
| INFO | azul brillante (`94`) |
| DEBUG | gris tenue (`2`, *faint*) |
| TRACE | gris apagado (`90`) |

Fecha y `[thread]` van en gris tenue y el logger en cian; el mensaje conserva el color por defecto para que el texto largo siga legible. A diferencia de `%highlight`, `%levelColor` da color propio a DEBUG y TRACE y respeta `spring.output.ansi.enabled`.

- El SQL de Hibernate se ve **solo** por `logging.level.org.hibernate.SQL: DEBUG`. No encender `spring.jpa.show-sql`: Hibernate imprime entonces una segunda copia por `System.out` (`Hibernate: …`) que no pasa por Logback, sin timestamp ni color, y cada query sale duplicada.
- `logging.level.org.hibernate.type.descriptor.sql.BasicBinder` ya no existe en Hibernate 7: los parámetros se loguean en `org.hibernate.orm.jdbc.bind` (TRACE).
- `tasks.named('test')` fija `spring.output.ansi.enabled=never`: los slices heredan el perfil `dev` y sin eso la consola de Gradle recibe secuencias ANSI.
- Si la salida se ve sin color al depurar desde VSCode, añadir `"console": "integratedTerminal"` a `.vscode/launch.json` (el *Debug Console* no renderiza ANSI).

## Dependencias críticas — versiones fijas

- **SpringDoc 3.0.3** — NO bajar a 2.x: causa `NoSuchMethodError: ControllerAdviceBean.<init>` con Spring Boot 4.x
- **MapStruct requiere AMBAS entradas** en `build.gradle`:
  ```groovy
  implementation 'org.mapstruct:mapstruct:1.6.0'
  annotationProcessor 'org.mapstruct:mapstruct-processor:1.6.0'
  ```

## Quirk: GlobalExceptionHandler + SpringDoc

El handler captura `Exception.class`. Sin los checks de SpringDoc intercepta `/docs` y `/swagger-ui` devolviendo 500.

El método `handleGlobalException` **debe**:
- Tener `throws Exception` en la firma
- Recibir `HttpServletRequest` (NO `WebRequest`) para leer el URI
- Llamar los helpers privados:
  - `isSpringDocException(Throwable ex)` — verifica paquetes `org.springdoc` / `io.swagger` en la cadena de causas
  - `isSpringDocEndpoint(HttpServletRequest request)` — verifica paths `/v3/api-docs`, `/swagger-ui`, `/swagger-resources`, `/webjars`

Referencia: `common/exception/GlobalExceptionHandler.java`

## Trampa: flag `-parameters` (500 en endpoints con `@RequestParam` / `@PathVariable`)

Si las clases se compilan sin `-parameters`, Spring Framework 7 no puede resolver el nombre de los parámetros y responde **500** en cualquier endpoint que use `@RequestParam` o `@PathVariable`:

```
java.lang.IllegalArgumentException: Name for argument of type [int] not specified,
and parameter name information not available via reflection.
Ensure that the compiler uses the '-parameters' flag.
```

Síntomas que confirman el problema:
- Fallan **todos** los endpoints con `@RequestParam`/`@PathVariable`; un `POST` con solo `@RequestBody` sí funciona.
- Swagger UI muestra `arg0`, `arg1`, … en lugar de los nombres reales (`page`, `size`, …).

Origen:
- `./gradlew bootRun` / `./gradlew build` → el plugin de Spring Boot de Gradle añade `-parameters` automáticamente (correcto).
- Ejecutar o depurar desde el IDE con su propio compilador (VSCode + extensión Java, salida en `bin/main`) **no** lo añade.

Reglas del proyecto:
- Todo `@RequestParam` y `@PathVariable` lleva nombre explícito: `@RequestParam(name = "page", ...)`, `@PathVariable("id")`.
- Para desarrollo usar `./gradlew bootRun`; para depurar, `./gradlew bootRun --debug-jvm` + configuración de *attach* al puerto 5005.

## Configuración externa y secretos

- El artefacto **no** fija perfil: se activa con `SPRING_PROFILES_ACTIVE`. `./gradlew bootRun` y
  `.vscode/launch.json` añaden `dev`; `make backend` también (ADR-0015).
- `app.api-key: ${API_KEY}` no admite cadena vacía: `ApiKeyInterceptor#validateConfiguration`
  lanza `IllegalStateException` al arrancar. La comparación usa `MessageDigest.isEqual`.
- En `prod` y `staging`, `DeploymentConfigValidator` aborta el arranque si faltan
  `DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, `CORS_ALLOWED_ORIGINS`,
  `AWS_S3_BUCKET_NAME` o `AWS_S3_PUBLIC_URL`, y rechaza los placeholders `dev-only-*`
  (ADR-0015, ADR-0016, ADR-0023). Catálogo completo: [`operations/configuration.md`](../operations/configuration.md).
- El pool de conexiones se ajusta con `DB_POOL_SIZE`, `DB_POOL_MIN_IDLE` y `DB_POOL_TIMEOUT` (ms).
- `AwsS3Config` usa credenciales estáticas solo si existen `AWS_ACCESS_KEY_ID` y
  `AWS_SECRET_ACCESS_KEY`; si no, `DefaultCredentialsProvider` (rol IAM, perfil local).
- Los placeholders `${VAR}` viven en `application.yml`, `application-dev.yml`,
  `application-staging.yml` y `application-prod.yml`; `.env` se importa **solo** en `dev`.
- Límites de cuerpo y timeouts son constantes (no variables de entorno):
  `RequestBodyLimitFilter` corta JSON > 1 MB con 413; Tomcat usa 20 s de
  `connection-timeout`, 15 s de keep-alive, 1000 conexiones y 100 en cola; las
  consultas JPA tienen 5 s y las llamadas a S3 10 s (5 s por intento). Ver
  [`architecture.md`](../architecture.md) → **Límites y timeouts**.

## Convenciones de nombres

| Tipo | Patrón |
|------|--------|
| Servicio | `*Service` (interfaz) + `*ServiceImpl` |
| DTO entrada | `Create*Request` / `Update*Request` |
| DTO salida básica | `*Dto` |
| DTO listado | `*SummaryDto` |
| DTO detalle | `*Detail` |
| Mapper | `*Mapper` (`componentModel = "spring"`) |
| Entidad | Sin sufijo, extiende `BaseEntity` |

## Entidades JPA — Reglas del proyecto

### Índices
- `unique = true` ya crea índice B-tree en PostgreSQL — **NO agregar `@Index` adicional para el mismo campo** (redundante).
- Un UNIQUE compuesto `(col_a, col_b)` cubre búsquedas por `col_a` — índice individual en `col_a` es redundante.
- Prefijo de nombres: `idx_{tabla}_{campo}` (ej: `idx_products_is_active`).
- **Máximo 5 índices por tabla** (contando los implícitos de constraints UNIQUE y PK). Más de 5 indica que la tabla necesita ser revisada o particionada.

### Tipos de columna
- Texto libre sin límite de negocio → `columnDefinition = "TEXT"` (`description`, `url`, `file_key`).
- Límite de negocio claro → `VARCHAR(n)` (`name`, `abbreviation`, `sku`).

### Auditoría
- Entidades que NO extienden `BaseEntity` y usan `@CreatedDate` necesitan `@EntityListeners(AuditingEntityListener.class)` explícito.

### Validaciones — Regla DTO vs Servicio

| Tipo | Dónde | Mecanismo | Ejemplo |
|------|-------|-----------|---------|
| Campo individual (`@NotNull`, `@Positive`, `@Min`) | **DTO** únicamente | Bean Validation | `@Positive BigDecimal salePrice` |
| Validación cruzada entre campos | **Service** | `InvalidRequestException` → HTTP 400 | `minStock <= maxStock` |
| Unicidad de negocio | **Service** | `BusinessException` → HTTP 409 | barcode/SKU duplicado |

- **NO duplicar** en el Servicio validaciones individuales que ya existen en el DTO.
- `BusinessException` ya está manejada en `GlobalExceptionHandler` y devuelve HTTP 409.
- `InvalidRequestException` se usa para validaciones cruzadas y parámetros de consulta;
  `GlobalExceptionHandler` la traduce a 400 con `errors.<campo>`.
- **Todo campo de texto nuevo lleva `@Size`** alineado con su columna
  (`VARCHAR(n)`) o con un límite de negocio si la columna es `TEXT`. Las listas
  de entrada llevan `@Size(max = ...)`. Sin ese límite, un exceso llega a
  PostgreSQL y se convierte en un 500 en lugar de un 400.
- **Campos JSON desconocidos:** `spring.jackson.deserialization.fail-on-unknown-properties`
  está activo. Un campo que no existe en el DTO es 400 con `errors.<campo>`; un
  typo no pasa en silencio.

## Patrón Mapper MapStruct

Todo `*Mapper` implementa estos 5 métodos:

```java
@Mapper(componentModel = "spring")
public interface {Resource}Mapper {
  {Resource} toEntity(Create{Resource}Request request);
  void updateEntity(Update{Resource}Request request, @MappingTarget {Resource} entity);
  {Resource}Dto toDto({Resource} entity);
  {Resource}SummaryDto toSummaryDto({Resource} entity);
  {Resource}Detail toDetail({Resource} entity);
}
```

Si hay diferencia de nombres entre entidad y DTO (ej: `isBase` → `isBaseUnit`), usar `@Mapping` explícito en cada método.

## Listados paginados — obligatorio en módulos nuevos

- `page` es **1-based** en la API: usar siempre `Pagination.toPageable(page, size, sort)`.
  `page < 1` es 400.
- `size` debe estar entre **1 y 100**; fuera de rango es 400.
- `sortBy` pasa por whitelist: `Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS)`.
  Un campo desconocido es **400**; ya no cae en `createdAt`.
- Declarar `private static final Set<String> ALLOWED_SORT_FIELDS` en cada controller.
- `direction` acepta `ASC`/`DESC` sin distinguir mayúsculas (converter en `WebConfig`);
  un valor desconocido es 400.
- `Sorting.resolve` agrega `createdAt DESC` como desempate para mantener la paginación estable.
- `days` (dashboard y reportes) se valida contra su rango y responde 400 fuera de él;
  no se recorta en silencio.
- Si el listado tiene filtro de estado, exponer `GET /api/{recurso}/stats` que devuelva `ApiResponse<StatusStatsDto>` (`total`, `active`, `inactive`).
- Inventario usa `GET /api/inventories/stats?warehouseId=...` con `InventoryStatsDto` (`total`, `lowStock`).
- **Búsqueda de texto (`q`):** parámetro opcional, máximo **200 caracteres**. Se normaliza con
  `common/specification/TextSearch.pattern` (`%termino%` en minúsculas) y se aplica con
  Specifications (`matchesSearch`) o JPQL; un `q` vacío no filtra y uno demasiado
  largo es 400 con `errors.q`. Expuesto en `/api/products` (nombre, SKU, barcode),
  `/api/inventories` (producto) y `/api/movements` (referencia, observaciones,
  bodega, proveedor).
- Agregar test de `getStats` en el `*ServiceTest` correspondiente.

## Autenticación y seguridad

- **Sesión `HttpOnly`**, no JWT. Cookie `BODEGATECH_SESSION`, 8h de inactividad y
  `SameSite=Lax` (`Secure` en prod).
- **Remember-me persistente** con `PersistentTokenBasedRememberMeServices` y la tabla
  `persistent_logins`; el token rota en cada uso.
- **CSRF** con `csrf.spa()`; login y registro se excluyen porque aún no hay sesión.
  Angular envía `X-XSRF-TOKEN` en peticiones mutantes.
- **Registro** crea siempre `OPERADOR`. El primer `ADMIN` se crea con
  `AdminBootstrap` (`APP_ADMIN_*`), nunca con una migración con contraseña.
- **Endpoints:** `/api/auth/register`, `/api/auth/login`, `GET /api/auth/me`,
  `PATCH /api/auth/me` (nombre), `PATCH /api/auth/password` (autoservicio) y
  `/api/auth/logout`.
- **Cambio de contraseña:** verifica la contraseña actual, conserva la sesión que lo solicita
  y revoca las demás sesiones y remember-me mediante `SessionRevocationService`.
- **Protección:** todo `/api/**` exige sesión salvo login/registro y el callback de Lambda,
  que sigue protegido por `X-Internal-Api-Key`. La cadena de seguridad es
  **deny-by-default**: solo se sirve lo que está en la lista blanca (`/error`,
  login/registro, callback, `/actuator/**`, Swagger y `/demo/**` de dev); el resto
  responde 403.
- **Idempotencia:** `IdempotencyFilter` (al final de la cadena de seguridad) exige
  `Idempotency-Key` en `POST /api/movements` y guarda la respuesta en `idempotency_keys`
  para repetirla sin volver a ejecutar el efecto. Estados `PROCESSING`/`COMPLETED`/`FAILED`,
  24 h de ventana y purga diaria con `IdempotencyCleanupJob`. Ver
  [`api-conventions.md`](api-conventions.md) → **Idempotencia en POST** y
  [ADR-0033](../adr/0033-idempotencia-en-post-con-tabla-de-claves.md).
- **Rate limiting:** `RateLimitFilter` limita por IP `POST /api/auth/login` y
  `POST /api/auth/register` (`RATE_LIMIT_*`); `LoginThrottleService` cuenta los fallos por
  cuenta (`APP_AUTH_MAX_FAILED_ATTEMPTS` / `APP_AUTH_LOCKOUT_MINUTES`). Ambos responden
  **429** con `Retry-After` y guardan el estado en memoria (una instancia). Ver ADR-0032.
- **Roles y autorización:** `UserRole` (`ADMIN`, `SUPERVISOR`, `OPERADOR`, `CONSULTOR`) se
  guarda en la tabla `user_roles` (varios roles por usuario). `@EnableMethodSecurity` +
  `@PreAuthorize` protege **todos** los endpoints; el patrón es
  `hasAnyRole('ADMIN','SUPERVISOR')` o `hasRole('ADMIN')`. La matriz completa está en
  [ADR-0020](../adr/0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md).
- **Documentación de roles en Swagger:** cada endpoint lleva `@ApiAccess` (roles) junto a su
  `@PreAuthorize`. `ApiAccessOperationCustomizer` añade los iconos al final del `summary`, la
  línea `**Roles:** ...` al final de la `description` (sin reemplazarla), la extensión
  `x-roles` y la respuesta `403`. `ApiAccessConsistencyTest` verifica que ambas anotaciones
  coinciden.
- **Datos sensibles:** `costPrice` (detalle de producto e inventario) e `inventoryValue`
  (dashboard) se omiten para `OPERADOR`; el filtrado ocurre en el servicio, no en Angular.
- **Tipo de movimiento:** `OPERADOR` solo registra entradas, salidas y traslados;
  `ADJUSTMENT_POS`/`ADJUSTMENT_NEG` exigen `ADMIN` o `SUPERVISOR` (validado en
  `InventoryMovementService`).
- **Gestión de usuarios:** `/api/users` permite listar, consultar, crear, editar y eliminar
  lógicamente. El borrado usa `deleted_at`; la desactivación rápida usa `is_active`. Ambos
  revocan sesiones y remember-me. El administrador no restablece contraseñas: cada usuario
  cambia la suya desde `Mi perfil` (ADR-0012).
- **Reglas de administración:** un admin no puede cambiar su propio rol, desactivarse ni
  eliminarse; tampoco se puede dejar el sistema sin administradores activos.
- **Último acceso:** `last_login_at` se actualiza en cada login correcto.
- **Swagger:** el esquema `sessionAuth` (cookie) es global; cada operación termina su título
  con los iconos de rol y añade la línea `**Roles:** ...` a su descripción. Login/registro,
  Actuator y el callback muestran su propio candado o ninguno. La leyenda de iconos está en
  la descripción del proyecto.

## Tests

- Tests de integración usan Testcontainers PostgreSQL — requieren Docker corriendo.
- Para correr un test individual: `./gradlew test --tests "com.afperdomo.bodegatech.module.X*"`
- Inventario de suites, convenciones y pendientes: [`testing.md`](testing.md).

## Migraciones — Liquibase

Ver `docs/architecture.md` → sección **Migraciones de base de datos (Liquibase)**.
El catálogo de tablas, constraints e índices está en [`database.md`](database.md).

- Scripts en `src/main/resources/db/changelog/`
- Naming SQL: `V{YYYYMMDD}{NNN}__{descripcion}.sql`
- Master changelog: `db/changelog/db.changelog-master.yaml`
- Nunca modificar un SQL ya aplicado. Crear nueva migración siempre.
