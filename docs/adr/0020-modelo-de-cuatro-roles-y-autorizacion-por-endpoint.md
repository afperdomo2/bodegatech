# ADR-0020: Modelo de cuatro roles y autorización por endpoint

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0011](0011-gestion-de-usuarios-multi-rol-y-soft-delete.md), [ADR-0012](0012-autoservicio-de-perfil-y-contrasena.md), [ADR-0013](0013-endpoint-agregado-de-dashboard.md)

## Contexto

El sistema nació con dos roles (`ADMIN` y `OPERADOR`) y una sola restricción real:
`/api/users/**` exigía `hasRole('ADMIN')`. El resto de los endpoints de `/api/**` solo
pedía sesión, de modo que un `OPERADOR` podía crear o eliminar productos, proveedores y
bodegas, registrar ajustes de stock y leer costos y el valor del inventario.

La operación de una bodega necesita separar cuatro responsabilidades que hoy están
mezcladas:

- administrar el sistema y los usuarios;
- dirigir la operación y aprobar ajustes;
- ejecutar la operación diaria;
- consultar y auditar sin modificar nada.

Además, el frontend solo ocultaba `/admin`; el resto de la UI mostraba acciones de
escritura a cualquier usuario. La documentación OpenAPI no indicaba qué rol requería cada
endpoint.

## Decisión

«Adoptamos cuatro roles planos (`ADMIN`, `SUPERVISOR`, `OPERADOR`, `CONSULTOR`), aplicamos
`@PreAuthorize` en cada endpoint con `hasAnyRole(...)` y documentamos los roles en OpenAPI
con una anotación propia y un `OperationCustomizer`, manteniendo la UI alineada mediante
permisos por acción.»

- `ADMIN`: superusuario. Todo, incluida la gestión de usuarios.
- `SUPERVISOR`: operación completa, catálogo de productos y proveedores, reportes y
  costos. No gestiona usuarios ni categorías, unidades o bodegas.
- `OPERADOR`: inventario y movimientos (entradas, salidas y traslados), lectura del
  catálogo. No ve costos ni valor del inventario, no registra ajustes y no accede a
  reportes.
- `CONSULTOR`: solo lectura de todo el sistema, incluidos costos y reportes. No gestiona
  usuarios.

Los roles siguen siendo planos y explícitos; no hay herencia entre ellos. Cada endpoint
declara la lista completa de roles que lo pueden invocar.

Reglas adicionales que no se pueden expresar solo con `@PreAuthorize`:

- El tipo de movimiento se valida en una política de dominio: `OPERADOR` no puede crear
  `ADJUSTMENT_POS` ni `ADJUSTMENT_NEG`.
- Los campos sensibles (`costPrice` en detalle de producto e inventario, `inventoryValue`
  en el dashboard) se omiten en el servidor para `OPERADOR`; no basta con ocultarlos en
  Angular.
- Los borrados físicos de productos, proveedores y bodegas quedan reservados a `ADMIN`.
- La corrección de un movimiento ya creado (`POST /api/movements/{id}/details`) queda en
  `ADMIN` y `SUPERVISOR`.

OpenAPI documenta los roles así: el `summary` termina con los iconos entre paréntesis y
la `description` conserva su texto original y añade una línea `**Roles:** ...`. La leyenda
vive en la descripción del proyecto. Un test de reflexión verifica que la anotación de
documentación coincide con el `@PreAuthorize`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener dos roles | Cero migración | No permite consulta sin escritura ni separar administración de operación | No cubre el alcance real |
| Tres roles (sin `CONSULTOR`) | Menos superficie | No hay perfil de auditoría/gerencia de solo lectura | El coste de un cuarto rol es marginal |
| Roles con herencia (`ADMIN` hereda `SUPERVISOR`) | Menos anotaciones | Concede permisos por accidente y dificulta la auditoría | Preferimos listas explícitas |
| Permisos granulares por acción | Máxima flexibilidad | Más tablas, más UI y más complejidad para el MVP | Los roles cubren el alcance actual |
| Autorización solo en `SecurityConfig` por ruta | Centralizada | Mezcla reglas y no distingue métodos del mismo recurso | `@PreAuthorize` ya es el patrón del proyecto |
| Documentar roles a mano en cada `@Operation` | Sin código nuevo | Deriva garantizada con 58 endpoints | La anotación + customizer evita duplicar |

## Consecuencias

- **Positivas:**
  - El backend impide lo que antes solo se ocultaba (o ni eso) en la SPA.
  - La matriz de permisos es explícita y auditable endpoint por endpoint.
  - Swagger muestra los roles sin depender de que alguien recuerde actualizar el texto.
  - El `OPERADOR` deja de ver costos y valor del inventario.
  - El `CONSULTOR` cubre auditoría y gerencia sin permisos de escritura.

- **Negativas / deuda asumida:**
  - `@PreAuthorize` y `@ApiAccess` son dos anotaciones por endpoint; un test de
    consistencia evita que se desincronicen.
  - Los tests de contrato (`@WebMvcTest` con `addFilters = false`) no ejercitan la
    autorización; hacen falta tests de seguridad con sesión real.
  - Los roles son globales: no hay alcance por bodega. Un operador ve todas las bodegas.
  - `inventory_movements` todavía no guarda `created_by`; la trazabilidad por usuario
    queda pendiente.
  - Los `DELETE` de productos, proveedores y bodegas siguen siendo físicos.

- **Neutras:**
  - El registro público sigue creando `OPERADOR`; en producción está deshabilitado.
  - El callback de Lambda sigue fuera del modelo de roles y usa `X-Internal-Api-Key`.
  - El frontend replica la matriz en un servicio de permisos; el backend es la fuente de
    verdad.

## Referencias

- [`docs/architecture.md`](../architecture.md)
- [`docs/backend/README.md`](../backend/README.md)
- [`docs/frontend/README.md`](../frontend/README.md)
- [`docs/backend/api-conventions.md`](../backend/api-conventions.md)
- [Spring Security — Method Security](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html)
- [SpringDoc — OperationCustomizer](https://springdoc.org/#how-can-i-customize-the-openapi-object)
