# Configuración y variables de entorno — BodegaTech

> [← Documentación](../README.md) · [Deployment](deployment.md)

> Fuente de verdad del contrato de configuración. El código y los perfiles de Spring
> definen los valores por defecto; este documento explica qué cambia por entorno, qué es
> obligatorio, qué es secreto y qué se toca solo en local.
>
> Para desplegar, ver [`deployment.md`](deployment.md). Para incidentes, [`RUNBOOK.md`](../../RUNBOOK.md).

## Principios

1. **Los defaults viven en `application.yml` y `application-{perfil}.yml`.** No se duplican
   en `.env.example`.
2. **`.env.example` es solo para desarrollo local.** Contiene lo que un desarrollador
   necesita cambiar para arrancar; el resto tiene default.
3. **En `prod` y `staging` no se lee `.env`.** Las variables se inyectan desde el entorno
   del despliegue o un secret manager.
4. **Obligatoria = falla al arrancar.** No se descubre en una petición posterior.
5. **Si un valor no cambia entre entornos, no es variable de entorno.** Es una constante,
   un dato de negocio o un default de configuración.

### Precedencia

Las variables del sistema operativo tienen prioridad sobre el `.env`. Los perfiles
(`application-{perfil}.yml`) sobrescriben `application.yml`. En desarrollo,
`application-dev.yml` importa `.env` con `spring.config.import`.

## Perfiles

| Aspecto | `dev` | `staging` | `prod` |
|---|---|---|---|
| Activación | `./gradlew bootRun` (añade `dev`) o `SPRING_PROFILES_ACTIVE=dev` | `SPRING_PROFILES_ACTIVE=staging` | `SPRING_PROFILES_ACTIVE=prod` |
| Datasource | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Changelog | `db.changelog-dev.yaml` (maestro + seed) | `db.changelog-master.yaml` | `db.changelog-master.yaml` |
| Logs | `DEBUG` del proyecto | `INFO` | `WARN` raíz, `INFO` proyecto |
| Cookies | `Secure=false` | `Secure=true` | `Secure=true` |
| Registro público | `true` | `false` | `false` |
| Sesión | Persistida en `.sessions/` | En memoria + remember-me | En memoria + remember-me |
| `.env` | Importado por `application-dev.yml` | No se lee | No se lee |

## Contrato local (`/.env.example`)

Estas son las únicas variables que un desarrollador debería tocar en local. Si una no
aparece aquí, su default está en `application.yml`.

| Variable | Obligatoria | Default | ¿Secreta? | Efecto |
|---|---|---|---|---|
| `DB_HOST` | Sí (dev) | — | No | Host de PostgreSQL local |
| `DB_PORT` | Sí (dev) | — | No | Puerto de PostgreSQL local (`5432`) |
| `DB_NAME` | Sí (dev) | — | No | Nombre de la base local |
| `DB_USER` | Sí | — | No | Usuario de la base |
| `DB_PASSWORD` | Sí | — | Sí en prod | Contraseña de la base; el valor del template es solo local |
| `API_KEY` | Sí, no vacía | — | Sí | Secreto del header `X-Internal-Api-Key` de los callbacks internos |
| `AWS_ACCESS_KEY_ID` | No | Vacío | Credencial | Clave estática de AWS; vacío = cadena por defecto del SDK |
| `AWS_SECRET_ACCESS_KEY` | No | Vacío | Sí, si se usa | Secreto de AWS; vacío = cadena por defecto del SDK |
| `AWS_S3_BUCKET_NAME` | No en dev | `bodegatech-uploads` | No | Bucket de imágenes |
| `AWS_S3_PUBLIC_URL` | No en dev | `https://bodegatech-uploads.s3.amazonaws.com` | No | URL pública/CDN de las imágenes |
| `CORS_ALLOWED_ORIGINS` | No en dev | `http://localhost:4200` | No | Orígenes permitidos; en dev incluye Swagger (`:8080`) |
| `APP_ADMIN_BOOTSTRAP_ENABLED` | No | `false` | No | Crea el primer `ADMIN` al arrancar |
| `APP_ADMIN_EMAIL` | Solo si bootstrap | Vacío | No | Email del admin inicial |
| `APP_ADMIN_PASSWORD` | Solo si bootstrap | Vacío | Sí | Contraseña del admin inicial; retirar tras el primer arranque |

## Contrato de despliegue (`prod` y `staging`)

Ambos perfiles usan las mismas variables obligatorias y el mismo changelog maestro. La
única diferencia es el nivel de logs.

| Variable | Obligatoria / default | ¿Secreta? | Efecto |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Obligatoria (`prod` o `staging`) | No | Selecciona el perfil; sin ella el artefacto no configura datasource |
| `DB_URL` | Obligatoria | No | JDBC URL de PostgreSQL |
| `DB_USER` | Obligatoria | No | Usuario de la base |
| `DB_PASSWORD` | Obligatoria | Sí | Contraseña de la base |
| `API_KEY` | Obligatoria, no vacía | Sí | Callback interno de Lambda; la app no arranca si falta o está vacía |
| `REMEMBER_ME_KEY` | Obligatoria | Sí | Firma los tokens de remember-me; sin default en prod/staging |
| `CORS_ALLOWED_ORIGINS` | Obligatoria | No | Orígenes reales de la SPA; la app no arranca si falta |
| `AWS_S3_BUCKET_NAME` | Obligatoria | No | Bucket de imágenes; sin default en prod/staging |
| `AWS_S3_PUBLIC_URL` | Obligatoria | No | URL pública/CDN; sin default en prod/staging |

`DeploymentConfigValidator` aborta el arranque si alguna de estas llega vacía. Además
rechaza placeholders de desarrollo (`dev-only-*`) en `API_KEY` y `REMEMBER_ME_KEY`.

### Secretos

| Variable | Cuándo es secreta | Rotación |
|---|---|---|
| `DB_PASSWORD` | Siempre | Coordinar con la base antes de reiniciar |
| `API_KEY` | Siempre | Actualizar también `internal_api_key` de Terraform y la env `API_KEY` de la Lambda |
| `REMEMBER_ME_KEY` | Siempre | Cambiarla invalida los remember-me existentes |
| `AWS_SECRET_ACCESS_KEY` | Solo si se usan claves estáticas | Preferir rol IAM; no definir claves en AWS |
| `APP_ADMIN_PASSWORD` | Solo durante el bootstrap | Retirar después del primer arranque |

Nunca se versionan valores reales. `.env` está en `.gitignore`; el repositorio solo
contiene `.env.example` con valores de ejemplo o vacíos.

## Base de datos y pool

| Variable | Perfil | Default | Efecto |
|---|---|---|---|
| `DB_HOST` | dev | — | Host local; no se usa en prod/staging |
| `DB_PORT` | dev | — | Puerto local; no se usa en prod/staging |
| `DB_NAME` | dev | — | Base local; no se usa en prod/staging |
| `DB_URL` | prod/staging | — | JDBC URL completa; no se usa en dev |
| `DB_USER` | todos | — | Usuario de la base |
| `DB_PASSWORD` | todos | — | Contraseña de la base |
| `DB_POOL_SIZE` | todos | `10` | Conexiones máximas del pool Hikari |
| `DB_POOL_MIN_IDLE` | todos | `5` | Conexiones mínimas inactivas |
| `DB_POOL_TIMEOUT` | todos | `30000` ms | Timeout para obtener una conexión |

## AWS y S3

| Variable | Perfil | Default | Efecto |
|---|---|---|---|
| `AWS_REGION` | todos | `us-east-2` | Región del cliente S3 |
| `AWS_ACCESS_KEY_ID` | todos | Vacío | Clave estática; vacío = `DefaultCredentialsProvider` |
| `AWS_SECRET_ACCESS_KEY` | todos | Vacío | Secreto estático; vacío = `DefaultCredentialsProvider` |
| `AWS_S3_BUCKET_NAME` | todos | `bodegatech-uploads` (dev) | Bucket de imágenes; obligatorio en prod/staging |
| `AWS_S3_PUBLIC_URL` | todos | URL del bucket de ejemplo (dev) | URL pública/CDN; obligatoria en prod/staging |
| `AWS_S3_PRESIGNED_EXPIRATION` | todos | `15` minutos | Validez de las URLs prefirmadas de subida |

En AWS se recomienda **no** definir `AWS_ACCESS_KEY_ID` ni `AWS_SECRET_ACCESS_KEY`: el SDK
usa el rol IAM de la instancia, tarea ECS/EKS o el perfil local.

## Autenticación, sesión y cookies

| Variable | Perfil | Default | Efecto |
|---|---|---|---|
| `APP_AUTH_REGISTRATION_ENABLED` | todos | `true` en base/dev; `false` en prod/staging | Registro público |
| `APP_AUTH_MAX_FAILED_ATTEMPTS` | todos | `5` | Intentos fallidos por cuenta antes de exigir espera |
| `APP_AUTH_LOCKOUT_MINUTES` | todos | `15` | Ventana de bloqueo en minutos |
| `REMEMBER_ME_KEY` | todos | Placeholder dev en base; obligatoria en prod/staging | Firma del token persistente |
| `REMEMBER_ME_VALIDITY_DAYS` | todos | `30` | Días de validez del token |
| `REMEMBER_ME_SECURE_COOKIE` | todos | `false` en base/dev; `true` en prod/staging | Cookie remember-me con `Secure` |
| `REMEMBER_ME_COOKIE_NAME` | todos | `BODEGATECH_REMEMBER_ME` | Nombre de la cookie persistente |
| `SESSION_TIMEOUT` | todos | `8h` | Inactividad máxima de la sesión |
| `SESSION_COOKIE_NAME` | todos | `BODEGATECH_SESSION` | Nombre de la cookie de sesión |
| `SESSION_COOKIE_SECURE` | todos | `false` en base/dev; `true` en prod/staging | Cookie de sesión con `Secure` |
| `SESSION_COOKIE_SAME_SITE` | todos | `lax` | `none` solo si SPA y API están en sitios distintos |
| `CSRF_COOKIE_DOMAIN` | todos | Vacío | `.bodegatech.com` si SPA y API están en subdominios |
| `SESSION_PERSISTENT` | dev | `true` | Tomcat serializa sesiones en disco al apagar |
| `SESSION_STORE_DIR` | dev | `${user.dir}/.sessions` | Directorio del fichero de sesiones |
| `SERVER_SERVLET_SESSION_COOKIE_DOMAIN` | prod/staging (opcional) | Vacío | Propiedad estándar de Spring Boot para compartir la cookie de sesión entre subdominios |

## CORS

| Variable | Default | Efecto |
|---|---|---|
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` en base; obligatoria en prod/staging | Orígenes permitidos |
| `CORS_ALLOWED_METHODS` | `GET,POST,PUT,DELETE,PATCH,OPTIONS` | Métodos permitidos |
| `CORS_ALLOWED_HEADERS` | `*` | Headers permitidos (`X-XSRF-TOKEN` debe estar cubierto) |
| `CORS_ALLOW_CREDENTIALS` | `true` | Necesario para cookies |
| `CORS_MAX_AGE` | `3600` segundos | Caché del preflight |

## Rate limiting

| Variable | Default | Efecto |
|---|---|---|
| `RATE_LIMIT_ENABLED` | `true` | Límite por IP en login/registro; `false` lo desactiva sin recompilar |
| `RATE_LIMIT_LOGIN_PER_MINUTE` | `10` | Peticiones por minuto y por IP en `POST /api/auth/login` |
| `RATE_LIMIT_REGISTER_PER_MINUTE` | `5` | Peticiones por minuto y por IP en `POST /api/auth/register` |
| `RATE_LIMIT_CLIENT_IP_HEADER` | Vacío | Header del proxy con la IP real; con Cloudflare, `CF-Connecting-IP` |

El rate limiting y el contador de fallos viven en memoria y son **por instancia**
([ADR-0032](../adr/0032-rate-limiting-y-proteccion-de-fuerza-bruta.md)).

## Bootstrap del primer ADMIN

| Variable | Default | Efecto |
|---|---|---|
| `APP_ADMIN_BOOTSTRAP_ENABLED` | `false` | `true` solo durante la creación inicial; idempotente |
| `APP_ADMIN_NAME` | `Administrador` | Nombre del admin inicial |
| `APP_ADMIN_EMAIL` | Vacío | Obligatorio si el bootstrap está activo |
| `APP_ADMIN_PASSWORD` | Vacío | Obligatorio si el bootstrap está activo; secreto |

## Servidor y management

| Variable | Default | Efecto |
|---|---|---|
| `SERVER_PORT` | `8080` | Puerto de la API |
| `MANAGEMENT_PORT` | `8081` | Puerto de Actuator; interno, no publicar |
| `MANAGEMENT_ADDRESS` | `127.0.0.1` | Interfaz de Actuator; el `Dockerfile` la fija en `0.0.0.0` sin mapear el puerto |

## Frontend (runtime)

No las lee Spring. La SPA carga `config.json` al arrancar.

| Variable | Obligatoria / default | Efecto |
|---|---|---|
| `API_URL` | Obligatoria al arrancar el contenedor | URL base de la API, con `/api` |
| `REGISTRATION_ENABLED` | `false` | Muestra o habilita el registro público en la SPA |

## Plataforma y contenedor

| Variable | Default | Efecto |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Sin default | Perfil de Spring (`prod`/`staging`); obligatorio al desplegar |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError ...` | Opciones de la JVM en el `Dockerfile` |
| `APP_VERSION` | `0.0.0-SNAPSHOT` | Versión horneada como build arg; el release la pasa desde el tag |
| `TZ` | `UTC` | Zona horaria del contenedor |
| `LOG_FILE` | `logs/bodegatech.json` | Ruta del log JSON en dev (`logback-spring.xml`) |
| `CONSOLE_LOG_THRESHOLD` | `INFO` | Nivel mínimo del appender de consola (`logback-spring.xml`) |
| `CONSOLE_LOG_CHARSET` | `UTF-8` | Charset del appender de consola |
| `CONSOLE_LOG_STRUCTURED_FORMAT` | `logstash` | Formato estructurado cuando el log sale por consola |

## Relación con Terraform y Lambda

| Secreto / variable | Dónde vive | Debe coincidir con |
|---|---|---|
| `API_KEY` | Backend (`app.api-key`) | `internal_api_key` de Terraform y env `API_KEY` de la Lambda |
| `backend_api_url` | Terraform (`terraform.tfvars`) | URL pública del backend, **sin** `/api` al final |
| `allowed_origins` | Terraform (CORS del bucket S3) | Origen de la SPA; no es el CORS del backend |
| `AWS_S3_BUCKET_NAME` | Backend | Bucket creado por Terraform (`{org}-{project}-{env}-uploads`) |

Detalle de despliegue: [`terraform/README.md`](../../terraform/README.md).

## Añadir una variable nueva

1. ¿Cambia entre entornos? Si no, es constante, dato de negocio o default de YAML; no la
   añadas como variable.
2. Declara el default en `application.yml` o en el perfil correspondiente.
3. Si es obligatoria en `prod`/`staging`, valídala en `DeploymentConfigValidator` y añade
   su test.
4. Añádela a `.env.example` **solo** si un desarrollador debe cambiarla en local.
5. Añádela a este catálogo y, si aplica, a [`deployment.md`](deployment.md).
6. Ejecuta `make env-check-template` y la suite de tests.

## Verificación

```bash
make env-check                  # valida .env y obligatorias de dev
PROFILE=prod make env-check     # valida obligatorias de prod/staging desde el entorno
make env-check-template         # valida .env.example y este catálogo contra application*.yml
```
