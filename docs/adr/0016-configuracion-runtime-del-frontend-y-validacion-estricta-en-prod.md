# ADR-0016: Configuración runtime del frontend y validación estricta en producción

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0015 (perfil explícito y secretos no vacíos), [`operations/deployment.md`](../operations/deployment.md)

## Contexto

Tras ADR-0015 el backend ya no hornea el perfil ni acepta secretos vacíos, pero quedaban dos
huecos de configuración:

1. **Frontend con configuración de build.** `environment.ts` y `environment.prod.ts` se eligen al
   compilar, y el `angular.json` no tenía `fileReplacements`: el build de producción seguía usando
   la URL de `localhost`. Cambiar la URL de la API o el registro obligaba a recompilar, y cada
   entorno necesitaba un artefacto distinto.
2. **Backend con defaults de desarrollo en producción.** `CORS_ALLOWED_ORIGINS`,
   `AWS_S3_BUCKET_NAME` y `AWS_S3_PUBLIC_URL` tenían valores por defecto pensados para local. Si
   faltaban en prod, la aplicación arrancaba con CORS restringido a `localhost` o con URLs de un
   bucket de desarrollo, sin avisar. El binding de Spring deja los placeholders sin resolver como
   texto literal, así que la ausencia de la variable no rompía el arranque.

## Decisión

«La configuración específica del entorno entra por variables de entorno y, si falta en producción,
el despliegue falla al arrancar o al cargar la SPA; nunca se asume un valor de desarrollo.»

Concretamente:

- El frontend carga `config.json` (junto a `index.html`) en un `provideAppInitializer` antes de
  arrancar. `API_URL` y `REGISTRATION_ENABLED` se escriben en ese archivo con
  `scripts/frontend-config.sh` (o `make config-frontend`). Valores vacíos o ausentes conservan los
  defaults del build, y `angular.json` gana `fileReplacements` para que el fallback de producción
  sea `environment.prod.ts`.
- En `prod` se declaran `CORS_ALLOWED_ORIGINS`, `AWS_S3_BUCKET_NAME` y `AWS_S3_PUBLIC_URL` sin
  valor por defecto. `ProdConfigValidator` las inyecta con `@Value` y aborta el arranque si faltan
  o llegan vacías.
- El pool de conexiones se externaliza con `DB_POOL_SIZE`, `DB_POOL_MIN_IDLE` y `DB_POOL_TIMEOUT`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener configuración de build y generar un artefacto por entorno | Cero código nuevo | Rompe build/release/run; exige recompilar para cambiar la URL | Es justo el problema a resolver |
| Servir `/env.js` con `window.__env` | Disponible antes del primer render | Requiere editar `index.html` y un entrypoint de contenedor | No hay Dockerfile de frontend; `config.json` es más simple |
| Inyectar el valor con `sed` sobre los chunks compilados | Sin fetch extra | Frágil: los nombres llevan hash y el texto puede repetirse | Mantenimiento insostenible |
| Dejar los defaults de dev y solo documentarlos | Sin cambios | Un despliegue incompleto arranca inseguro o roto en silencio | Contradice ADR-0015 |
| Validar con `@ConfigurationProperties` + `@Validated` | Declarativo | El binding deja `${VAR}` literal; `@NotBlank` no detecta la variable ausente | No detecta el caso real |
| Fallar en el frontend si `config.json` no existe | Garantiza configuración explícita | Rompe `pnpm start` y cualquier hosting que no lo genere | El fallback al build es suficiente |

## Consecuencias

- **Positivas:** el mismo build de la SPA sirve para dev, staging y prod; un prod sin CORS o sin
  bucket no arranca; el pool se ajusta sin recompilar.
- **Negativas / deuda asumida:** el hosting debe generar y servir `config.json` sin caché. Existe
  una petición extra al arrancar la SPA (aceptable, es un archivo pequeño).
- **Neutras:** `environment.prod.ts` pasa a ser el fallback del build, no la fuente de verdad. Los
  tests del frontend siguen usando los valores de `environment.ts`.

<!-- Incluye lo que hay que recordar al tocar esta área: requisitos, límites conocidos, trabajo pendiente. -->

## Referencias

- [The Twelve-Factor App — III. Config](https://12factor.net/config)
- [`../deployment.md`](../operations/deployment.md) — variables obligatorias y despliegue del frontend
- [`../frontend.md`](../frontend/README.md) — configuración runtime de la SPA
