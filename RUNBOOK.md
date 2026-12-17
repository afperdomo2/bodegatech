# 🚨 RUNBOOK — BodegaTech

Guía de operación e incidentes. Está escrita para leerse **con prisa y con algo roto**: primero el
síntoma, luego el comando, luego cómo saber que quedó resuelto.

> **Si solo tienes 30 segundos:** mira la tabla de la sección 0 y salta al playbook. No improvises comandos
> destructivos (`reset`, `tf-destroy`, `ddl-auto: update`).

| Leyenda | Significado |
|---|---|
| ✅ | Comando/procedimiento probado en local el 2026-11-30 |
| ⚠️ | No probado, depende de AWS o de un incidente real: verifica antes de confiar |
| 🧨 | Destructivo: puede borrar datos o infraestructura |

**Última verificación global:** 2026-11-30 · **Mantenimiento:** sección 7.

---

## 📚 Contenido

0. [En 30 segundos](#0-en-30-segundos)
1. [Mapa y dependencias](#1-mapa-y-dependencias)
2. [Operación rutinaria](#2-operación-rutinaria)
3. [Playbooks de incidente](#3-playbooks-de-incidente)
4. [Comandos de rescate](#4-comandos-de-rescate)
5. [Datos: backup y restauración](#5-datos-backup-y-restauración)
6. [Secretos](#6-secretos)
7. [Mantenimiento del runbook](#7-mantenimiento-del-runbook)

---

## 0. En 30 segundos

| Síntoma | Sección |
|---|---|
| El backend no arranca o muere al iniciar | 3.1 |
| El backend responde pero `readiness` da 503 | 3.2 |
| Errores 500 en endpoints | 3.3 |
| La subida de imágenes falla (presigned) | 3.4 |
| La imagen se queda en `PENDING` y nunca llega a `READY` | 3.5 |
| Hay mensajes en la DLQ o suena la alarma | 3.6 |
| El CI de GitHub está en rojo | 3.7 |
| Usuarios reciben 429 en login o registro | 3.8 |
| Necesito arrancar, parar o recrear el entorno | 2 |
| No sé qué comando usar | 4 |

**Dónde está cada cosa**

| Pieza | Local | AWS (dev) |
|---|---|---|
| SPA Angular | `http://localhost:4200` | — |
| API | `http://localhost:8080` | — |
| Actuator (health) | `http://localhost:8081` | — |
| PostgreSQL | `localhost:5432` | — |
| Swagger UI | `http://localhost:8080/swagger-ui.html` | — |
| OpenAPI JSON | `http://localhost:8080/docs` | — |
| Bucket S3 | — | `afperdomocorp-bodegatech-dev-uploads` |
| Cola / DLQ | — | `...-product-images-processing-queue` / `...-dlq` |
| Lambda | — | `bodegatech-dev-product-image-processor` |
| Logs Lambda | — | `/aws/lambda/bodegatech-dev-product-image-processor` |

La región es **us-east-2** (default de `application.yml`; se puede sobreescribir con `AWS_REGION`). Los nombres salen de
`cd terraform/environments/dev && terraform output`; si cambian, actualiza esta tabla.

### 🚫 No tocar sin pensar

- `make reset` y `make tf-destroy` 🧨: borran la base de datos y la infra de dev.
- `spring.jpa.hibernate.ddl-auto: update`: prohibido. El esquema lo gobierna Liquibase.
- Un changeset de Liquibase **ya aplicado**: no se edita; se corrige con uno nuevo.
- Cambiar `API_KEY` en un solo sitio: el backend y la Lambda deben coincidir.
- `terraform apply` sin `make tf-plan` y sin leer el plan.

---

## 1. Mapa y dependencias

```
 Navegador
    │ HTTP
    ▼
 SPA :4200 ──► API :8080 ──► PostgreSQL :5432
                  │
                  ├─ firma URL ──► S3 (products/*)
                  │                   │ evento
                  │                   ▼
                  │                 SQS ──► Lambda ──► WebP en S3
                  │                   │                 │
                  │                   └─ 3 fallos ──► DLQ
                  │                                     │
                  └── PATCH /api/product-images/{id}/processed ◄─┘
```

| Si falla | Cómo se manifiesta |
|---|---|
| PostgreSQL | El backend no arranca (`validate` falla) o `readiness` responde 503. |
| Credenciales AWS / bucket | La generación de presigned URLs falla; subir imagen devuelve error. |
| SQS o Lambda | Las imágenes quedan en `PENDING`; nunca llega el callback `READY`. |
| Túnel de Cloudflare | Lambda no alcanza el backend; tras 3 intentos el mensaje va a la DLQ. |
| `API_KEY` desalineada | El callback responde **403**; reintentos → DLQ. |

---

## 2. Operación rutinaria

### Arrancar el entorno local

```bash
cp .env.example .env          # solo la primera vez; completa API_KEY (AWS es opcional)
make env-check                # valida DB_* y API_KEY
make up                       # PostgreSQL en Docker
make backend                  # API en :8080 (perfil dev)
make frontend                 # SPA en :4200 (otra terminal)
```

Comprobar que está sano ✅:

```bash
curl -s http://localhost:8081/actuator/health | jq .status
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8081/actuator/health/readiness
```

Esperado: `"UP"` y `200`. En `dev` el health muestra detalles (incluido `db`).

En `dev` las sesiones sobreviven a los reinicios del backend: Tomcat las guarda en
`.sessions/` al apagar de forma ordenada. Si necesitas que todos vuelvan a iniciar sesión,
para el backend y borra ese directorio (`rm -rf .sessions`). Un `kill -9` también las pierde.
Detalle en [`docs/operations/deployment.md`](docs/operations/deployment.md#sesión-persistente-solo-dev) y
[ADR-0028](docs/adr/0028-persistencia-de-sesiones-de-tomcat-en-desarrollo.md).

Métricas (si algo va lento o falla):

```bash
# pool de conexiones y latencia HTTP
curl -s http://localhost:8081/actuator/prometheus \
  | grep -E '^hikaricp_connections_(active|pending)|^http_server_requests_seconds_count'
```

### Observabilidad local (Grafana)

```bash
make backend-obs   # backend con Actuator en 0.0.0.0:8081 y logs JSON
make obs-up        # Prometheus, Alertmanager, Loki, Alloy y Grafana
```

| Síntoma | Causa / solución |
|---|---|
| El target sale `down` en Prometheus | El backend arrancó con `127.0.0.1`; usa `make backend-obs` |
| Grafana no carga el dashboard | `make obs-logs`; revisar los montajes de provisioning |
| La alerta no llega al sink | `curl localhost:9093/api/v2/alerts` y `make obs-logs` |
| No aparecen logs en Loki | ¿Existe `logs/bodegatech.json`? ¿Alloy está arriba? `curl localhost:3100/ready` |
| Explore falla con `ChunkLoadError` al abrir Loki | Plugin actualizado en caliente; `Ctrl+Shift+R` y cerrar otras pestañas. Desde 2026-12-04 la versión está fijada en `compose.yml` |
| Quiero borrar el histórico | `make obs-reset` |

Logs del backend:

```bash
make logs-backend     # sigue logs/bodegatech.json
# Grafana → Explore → Loki:
#   {app="bodegatech"} |= "8f3c1a"
#   {app="bodegatech"} | json | level="ERROR"
```

### Alertas

| Alerta | Qué mirar primero |
|---|---|
| `BackendDown` | ¿Proceso vivo? `curl :8081/actuator/health`. ¿Túnel? `make aws-doctor` |
| `HighErrorRate` | Logs de `ERROR` en Loki y el endpoint afectado |
| `HighLatency` | p95, `hikaricp_connections_pending` y queries lentas |
| `DbPoolExhausted` | Tamaño del pool (`DB_POOL_SIZE`) y queries que retienen conexión |
| `JvmHeapHigh` | Heap y GC; ¿fuga o carga puntual? |
| `TomcatThreadsHigh` | Hilos ocupados; requests lentos bloqueando el pool |
| `ImagesProcessingStuck` | Imágenes en `PROCESSING` 10 min: túnel de Cloudflare, Lambda o DLQ |

- Estado, silencios e historial: <http://localhost:9093>.
- Email de la alerta (dev): <http://localhost:8025> (Mailpit).
- Entregas recibidas en dev: `make obs-logs`.
- `BackendDown` inhibe latencia, 5xx, hilos e imágenes atascadas para evitar ruido.
- Para probar la tasa de 5xx sin romper nada: `make demo-errors` (endpoint `GET /demo/error`,
  solo `dev`). El panel se pone al 100 %; la alerta necesita 5 min de tráfico.
- Las reglas se validan con `make obs-test-rules`.

### Parar / recrear

```bash
make down      # para PostgreSQL y conserva los datos
make reset     # 🧨 borra el volumen y recrea la BD vacía
```

Tras `make reset`, el siguiente `make backend` aplica todo el changelog de Liquibase desde cero.

### Ver logs

```bash
make logs                                         # PostgreSQL, en vivo
docker compose -f compose.dev.yml ps              # estado y salud
docker compose -f compose.dev.yml logs --tail=200 postgres
```

El backend escribe a la consola del proceso `make backend`; no hay archivo de log.

### Rotar la API key interna

La clave compartida viaja en `X-Internal-Api-Key`. Debe ser la misma en `.env` (`API_KEY`) y en
`terraform/environments/dev/terraform.tfvars` (`internal_api_key`).

```bash
openssl rand -hex 32        # genera la nueva clave
# 1) actualizar API_KEY en .env
# 2) actualizar internal_api_key en terraform/environments/dev/terraform.tfvars
make tf-plan && make tf-apply   # propaga la clave a la Lambda
make backend                    # reinicia el backend con la nueva clave
```

⚠️ Durante la rotación, los callbacks en vuelo fallarán con 403 y pueden acabar en la DLQ. Hazlo
sin imágenes procesándose.

### Infraestructura AWS (dev)

```bash
make tf-init        # una vez / tras cambiar backend.tf
make tf-plan        # genera dev.tfplan, no aplica nada
make tf-apply       # aplica el plan revisado
make tf-output      # bucket, colas y Lambda
make aws-doctor     # diagnóstico de solo lectura: Lambda, SQS, alarmas, SNS, túnel y logs
```

`make aws-doctor` no escribe nada en AWS y solo opera sobre recursos `-dev-`; si algo no
cuadra, lo dice con ✅/⚠️/❌ y sugiere el siguiente comando.

Nunca `apply` sin `plan` y sin confirmación explícita. `make tf-destroy` exige `CONFIRM=dev` 🧨.

### Túnel para el callback de Lambda

La Lambda necesita una URL pública hacia tu backend local:

```bash
make tunnel        # abre https://<algo>.trycloudflare.com
```

La URL cambia en cada ejecución. Actualiza `backend_api_url` en `terraform.tfvars` con la **base sin
`/api`** (la Lambda añade `/api/product-images/...`), corre `make tf-plan && make tf-apply` y
verifica que la Lambda tenga la nueva `API_URL`:

```bash
aws lambda get-function-configuration \
  --function-name bodegatech-dev-product-image-processor \
  --query 'Environment.Variables.API_URL' --output text
```

### Alertas de CloudWatch (dev)

Las dos alarmas del módulo notifican por SNS a los emails de `alarm_emails` (en `terraform.tfvars`, nunca en el repo).

```bash
cd terraform/environments/dev

# 1) Tras el apply, confirmar la suscripción (AWS manda un correo; sin el clic no llega nada)
aws sns list-subscriptions-by-topic \
  --topic-arn $(terraform output -raw alarm_topic_arn) \
  --query 'Subscriptions[].[Protocol,Endpoint,SubscriptionArn]' --output table
# SubscriptionArn = "PendingConfirmation" -> falta confirmar

# 2) Probar el cableado sin provocar un fallo real
aws cloudwatch set-alarm-state \
  --alarm-name bodegatech-dev-image-dlq-messages-high \
  --state-value ALARM \
  --state-reason "prueba manual de notificacion"
```

Si `alarm_topic_arn` está vacío, el módulo no creó topic: falta añadir emails en `alarm_emails`.

---

## 3. Playbooks de incidente

Formato: **síntoma → impacto → comprobar → causa probable → acción → verificar**.

### 3.1 El backend no arranca

**Síntoma:** `make backend` termina con excepción; el puerto 8080 no responde.
**Impacto:** la SPA no puede operar; no hay API.

**Comprobar (en orden):**

```bash
# 1. ¿Existe .env?
test -f .env && echo OK || echo 'Falta .env: make env'

# 2. ¿PostgreSQL está arriba y sano?
docker compose -f compose.dev.yml ps

# 3. ¿El puerto está ocupado?
ss -ltnp | grep ':8080' || echo '8080 libre'

# 4. Arranca con el log completo
make backend
```

**Causa probable y acción:**

| Mensaje / señal | Causa | Acción |
|---|---|---|
| `Connection refused` a `localhost:5432` | PostgreSQL apagado | `make up` |
| `DB_NAME is required` o variables vacías | `.env` ausente o incompleto | `cp .env.example .env` y completar |
| `API_KEY es obligatoria y no puede estar vacía` | `API_KEY=` vacía en el entorno | Definir un secreto real (no vacío) y `make env-check` |
| `Configuración de despliegue incompleta: define ...` | Falta una obligatoria de prod/staging (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, `CORS_ALLOWED_ORIGINS` o `AWS_S3_*`) | Definir la variable con el valor del entorno; ver `docs/operations/configuration.md` |
| `Configuración de despliegue insegura: ... conserva un valor de desarrollo` | Se desplegó con `API_KEY` o `REMEMBER_ME_KEY` de `.env` | Usar el secreto real del entorno; nunca `dev-only-*` |
| `url attribute is not specified` o `claims to not accept jdbcUrl, ${DB_URL}` | Arranque sin perfil (JAR sin `SPRING_PROFILES_ACTIVE`) | `SPRING_PROFILES_ACTIVE=prod` (o `staging`); en local `make backend` |
| `Schema-validation: missing table/column` | Entidad sin migración | Crear changeset nuevo; no usar `ddl-auto: update` |
| `Validation Failed: ... checksum` | Se editó un changeset ya aplicado | Revertir la edición y añadir un changeset nuevo |
| `Port 8080 was already in use` | Otro proceso/backend viejo | Matar el proceso (`kill <pid>`) o cambiar `SERVER_PORT` |
| 500 en **todos** los endpoints con `@RequestParam`/`@PathVariable` | Bytecode sin `-parameters` (IDE) | Ejecutar con `./gradlew bootRun` / `make backend` |

**Verificar:** `curl -s http://localhost:8081/actuator/health` → `UP`.

**Si no se resuelve:** copia el stacktrace completo y el resultado de los 4 checks. No borres el
volumen como “solución”.

### 3.2 Backend vivo pero `readiness` 503

**Síntoma:** `liveness` responde 200 pero `readiness` responde 503.
**Impacto:** el balanceador/plataforma no enviaría tráfico; en local la API puede fallar.

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8081/actuator/health/liveness
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8081/actuator/health/readiness
curl -s http://localhost:8081/actuator/health | jq '.components.db'
```

- `liveness` 200 + `readiness` 503 + `db` DOWN → PostgreSQL caído o credenciales incorrectas:
  `make up`, `make psql`, y revisa `DB_*` en `.env`.
- `readiness` 503 al arrancar y luego 200 → migraciones de Liquibase en curso; espera.
- `db` UP pero 503 → revisa el detalle del grupo `readiness` en el health de `dev`.

**Verificar:** `readiness` 200 y una llamada real a `GET /api/products` responde 200.

### 3.3 Errores 500 en endpoints

**Síntoma:** la SPA muestra error; la respuesta es `application/problem+json` con
`"type": ".../internal-error"`.
**Impacto:** funcionalidad rota para el usuario.

**Comprobar:**

```bash
# Reproduce y mira el status + body
curl -i http://localhost:8080/api/products

# Busca el stacktrace en la consola del backend (perfil dev loguea DEBUG)
```

**Causa probable:**

| Señal | Causa | Acción |
|---|---|---|
| `OptimisticLockException` | Dos ediciones concurrentes (`@Version`) | Recargar y reintentar; hoy se mapea a 500 (deuda conocida) |
| `NoResourceFoundException` / `NoHandlerFoundException` | Ruta inexistente capturada por `handleUnexpected` | Revisar la ruta (`/api/...`); corregir el caller |
| Errores al abrir Swagger UI | `GlobalExceptionHandler` captura excepciones de SpringDoc | Excluir SpringDoc de `handleUnexpected` |
| `NullPointerException` en un servicio | Bug de lógica | Test de regresión + fix |

**Verificar:** el endpoint devuelve 2xx con `ApiResponse`, o el error esperado (400/404/409), no 500.

### 3.4 La subida de imágenes falla

**Síntoma:** al subir una imagen, el `PUT` a S3 falla (403/400) o el backend no genera la URL.
**Impacto:** no se pueden crear/actualizar imágenes de producto.

**Comprobar:**

1. `POST /api/products/{productId}/images/presigned` responde 2xx con URLs.
2. En la pestaña Network del navegador, el `PUT` a S3:
   - **403 `SignatureDoesNotMatch`** → credenciales/reloj/región incorrectos.
   - **403 CORS** → el origen no está permitido en el bucket.
   - **400/403 expirada** → pasaron más de `AWS_S3_PRESIGNED_EXPIRATION` minutos (15 por defecto).
3. Credenciales y bucket en `.env`: `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`,
   `AWS_REGION`, `AWS_S3_BUCKET_NAME`. Si las claves están vacías se usa el rol IAM/perfil de AWS:
   el error típico es `Unable to load credentials from any of the providers` o un 403 del rol.

```bash
aws s3 ls s3://afperdomocorp-bodegatech-dev-uploads/products/ --summarize | tail -3
```

**Acción:** corregir la causa y volver a pedir la URL (no reutilizar una expirada). Si el bucket o
CORS cambiaron, revisar `terraform/modules/image-processing/main.tf` y aplicar el plan.

**Verificar:** el `PUT` devuelve 200 y el objeto aparece en `products/`.

### 3.5 La imagen no llega a `READY`

**Síntoma:** la imagen queda en `PENDING`; no hay `thumbnailKey`/`mediumKey`.
**Impacto:** la imagen no se muestra en la SPA.

Cadena a comprobar, en orden:

```bash
# 0. Resumen automático (desde la raíz del repo): config, colas, alarmas, SNS, túnel y logs
make aws-doctor

cd terraform/environments/dev
Q=$(terraform output -raw sqs_queue_url)
D=$(terraform output -raw sqs_dlq_url)
F=bodegatech-dev-product-image-processor

# 2. ¿Hay mensajes en la cola principal o en la DLQ?
aws sqs get-queue-attributes --queue-url "$Q" \
  --attribute-names ApproximateNumberOfMessages ApproximateNumberOfMessagesNotVisible
aws sqs get-queue-attributes --queue-url "$D" \
  --attribute-names ApproximateNumberOfMessages

# 2. ¿La Lambda está activa y con trigger?
aws lambda get-function-configuration --function-name "$F" --query '{State:State,API_URL:Environment.Variables.API_URL}'
aws lambda list-event-source-mappings --function-name "$F" --query 'EventSourceMappings[].State'

# 3. ¿Qué dicen los logs?
aws logs tail /aws/lambda/"$F" --since 30m --filter-pattern ERROR
```

> Un **timeout** no deja línea `ERROR`: el runtime mata el proceso. Ese caso se ve en la métrica
> `AWS/Lambda Errors` (lo comprueba `make aws-doctor`), no con `filter-pattern ERROR`.

**Causa probable:**

| Señal | Causa | Acción |
|---|---|---|
| Cola con mensajes y sin logs de invocación | Event source mapping deshabilitado | Rehabilitar el mapping en AWS/Terraform |
| `Backend respondió con status 403` | `API_KEY` ≠ `internal_api_key` de la Lambda | Rotar/alinear la clave (sección 2) |
| `Backend respondió con status 500` | Ruta del callback mal formada o error del backend | Revisar `API_URL` y la sección 3.3 |
| Timeout / `ECONNREFUSED` | Túnel caído o URL vieja | `make tunnel` + actualizar `backend_api_url` + `tf-apply` |
| `ERROR` por imagen inválida | Archivo corrupto o formato no soportado | Descartar ese mensaje tras inspeccionarlo |

> Caso observado (2026-11-28): el callback llegó a `/product-images/...` sin `/api`, el backend
> respondió 500 y 4 mensajes acabaron en la DLQ. Revisar siempre la ruta que construye el caller.

> **Trampa de despliegue:** cambiar `lambda/index.js` no actualiza la Lambda por sí solo. Terraform
> empaqueta y despliega con `make tf-plan && make tf-apply` (`source_code_hash`). Verifica
> `LastModified` antes de dar por desplegado un fix.

**Verificar:** la cola vuelve a 0, la DLQ no crece y la imagen pasa a `READY` con sus dos claves.

### 3.6 Mensajes en la DLQ

**Síntoma:** `ApproximateNumberOfMessages` de la DLQ > 0, o alarma
`bodegatech-dev-image-dlq-messages-high` (umbral: `>= 1` mensaje en 5 min).
**Impacto:** imágenes que nunca se procesarán solas.

**Comprobar (⚠️ `receive-message` oculta el mensaje 30 s):**

```bash
cd terraform/environments/dev
D=$(terraform output -raw sqs_dlq_url)

aws sqs get-queue-attributes --queue-url "$D" --attribute-names ApproximateNumberOfMessages
aws sqs receive-message --queue-url "$D" --max-number-of-messages 1 \
  --message-attribute-names All --query 'Messages[0].Body' --output text
```

Lee el `Body` para identificar producto/imagen y el error. Después revisa los logs (sección 3.5).

**Acción:**

1. Corrige la causa raíz (clave, túnel, ruta, archivo inválido). **No re-envíes nada antes.**
2. Re-encola el mensaje corregido con `aws sqs send-message` a la cola principal, o usa la
   *DLQ redrive* de la consola de SQS. ⚠️ No hay tarea de redrive automatizada en este repo.
3. No borres mensajes sin haberlos inspeccionado: son la única evidencia del fallo.

**Verificar:** el mensaje procesa, la imagen pasa a `READY` y la DLQ vuelve a 0.

**Si no se resuelve:** conserva el `Body` y los logs; para y documenta en la sección 7.

### 3.7 CI en rojo

**Síntoma:** falla `backend-ci.yml` o `frontend-ci.yml` en un push/PR.
**Impacto:** el cambio no se puede integrar.

**Backend:**

```bash
make test-backend-coverage     # requiere Docker
```

| Falla en | Causa | Acción |
|---|---|---|
| Tests de repositorio | Docker no corre en el runner/local | Verificar Docker; el error es de conexión, no de compilación |
| JaCoCo | Cobertura < 85% líneas / 75% ramas | Añadir tests; el reporte está en `build/reports/jacoco/` |
| Compilación | Java distinto de 25 | Usar el toolchain de Gradle |

**Frontend:**

```bash
cd frontend
pnpm install --frozen-lockfile
pnpm build        # = ng lint && ng build
pnpm test
```

| Falla en | Causa | Acción |
|---|---|---|
| `--frozen-lockfile` | `package.json` cambió sin actualizar `pnpm-lock.yaml` | `pnpm install` y commitear ambos |
| Lint | `@typescript-eslint/no-explicit-any`, `consistent-type-imports` son error | Corregir; `pnpm lint:fix` ayuda |
| Build | Error de Angular/Tailwind | Reproducir en local con `pnpm build` |

**Verificar:** el mismo comando pasa en local y el workflow vuelve a verde.

---

### 3.8 Usuarios reciben 429 en login o registro

**Síntoma:** `POST /api/auth/login` o `/register` responde `429` con `Retry-After`.
**Impacto:** un usuario legítimo no puede entrar; un atacante está siendo frenado.

**1. Distinguir la causa.** El campo `detail` lo dice:

| `detail` | Causa | Dónde mirar |
|---|---|---|
| «Has hecho demasiados intentos…» | Límite por IP/ruta | `RateLimitFilter`; log `Límite de peticiones superado` |
| «Demasiados intentos fallidos…» | Contador por cuenta | `LoginThrottleService`; log `Cuenta bloqueada temporalmente` |

```bash
curl -i -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"usuario@example.com","password":"..."}'
```

**2. Si es un falso positivo por IP compartida** (oficina, NAT o el propio túnel):
comprobar que `RATE_LIMIT_CLIENT_IP_HEADER` está configurado. Sin él, todos los
clientes del túnel comparten la IP del proxy y el límite se agota entre todos.

```bash
# En prod/staging (Cloudflare): debe ser CF-Connecting-IP.
# En local el default es vacío; si lo defines, va en .env.
```

**3. Alivio inmediato.** Esperar los segundos de `Retry-After` (el bloqueo por cuenta
se recupera solo). Si el límite por IP bloquea a usuarios legítimos, subir
`RATE_LIMIT_LOGIN_PER_MINUTE` o poner `RATE_LIMIT_ENABLED=false` y **reiniciar el
proceso** (no hace falta reconstruir la imagen). Volver a activarlo cuando pase la
causa.

**4. Verificar.**

```bash
for i in $(seq 1 12); do
  curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost:8080/api/auth/login \
    -H 'Content-Type: application/json' \
    -d '{"email":"x@y.com","password":"mala"}'
done
# Esperado: diez 401 y luego 429. Tras esperar Retry-After, vuelve a 401.
```

> El estado del rate limiting vive en memoria: **reiniciar el backend borra los
> contadores**. Es intencionado en el diseño actual de una instancia (ADR-0032); si
> se escala horizontalmente, cada instancia cuenta por su cuenta.

---

## 4. Comandos de rescate

```bash
# --- Local ---
make help                                      # todos los comandos
make health                                    # curl a /actuator/health
make psql                                      # psql dentro del contenedor
docker compose -f compose.dev.yml ps
docker compose -f compose.dev.yml logs --tail=200 postgres
ss -ltnp | grep -E ':(8080|4200|5432)'

# --- API ---
curl -i http://localhost:8081/actuator/health
curl -i http://localhost:8081/actuator/health/readiness
curl -i http://localhost:8080/api/products

# --- AWS (dev) ---
cd terraform/environments/dev
terraform output
aws sts get-caller-identity
aws sqs get-queue-attributes --queue-url "$(terraform output -raw sqs_queue_url)" \
  --attribute-names All
aws sqs get-queue-attributes --queue-url "$(terraform output -raw sqs_dlq_url)" \
  --attribute-names ApproximateNumberOfMessages
aws lambda get-function-configuration \
  --function-name bodegatech-dev-product-image-processor
aws lambda list-event-source-mappings \
  --function-name bodegatech-dev-product-image-processor
aws logs tail /aws/lambda/bodegatech-dev-product-image-processor --since 30m --follow
aws cloudwatch describe-alarms --alarm-name-prefix bodegatech-dev
```

---

## 5. Datos: backup y restauración

La base de datos de desarrollo vive en el volumen Docker `bodegatech-dev_postgres_data`. `make down`
lo conserva; `make reset` lo borra 🧨.

### Backup

```bash
mkdir -p ~/backups
docker compose -f compose.dev.yml exec -T postgres \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' \
  > ~/backups/bodegatech-$(date +%F-%H%M).dump
```

### Restauración

```bash
# 1) Vaciar la base (DESTRUCTIVO) o usar una base nueva
make reset

# 2) Restaurar el dump
docker compose -f compose.dev.yml exec -T postgres \
  sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' \
  < ~/backups/bodegatech-AAAA-MM-DD-HHMM.dump
```

**Verificar:** `make psql` → `\dt` lista las tablas y `SELECT count(*) FROM products;` devuelve datos.
Después, `make backend` debe arrancar con `validate` en verde.

> No hay backups automáticos ni retención: es responsabilidad de quien opera. En producción esto
> sería un requisito, no una opción.

---

## 6. Secretos

| Secreto | Dónde vive | Notas |
|---|---|---|
| `DB_PASSWORD` | `.env` (local), variable de entorno (prod) | `.env` está gitignored |
| `API_KEY` | `.env` y `terraform.tfvars` (`internal_api_key`) | Deben coincidir; se envía como `X-Internal-Api-Key` |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` | `.env` (local) | En prod, rol/credenciales del entorno, nunca en el repo |
| Credenciales de Terraform | `~/.aws` o variables | No se versionan |

Reglas:

- Nunca commitear `.env`, `*.tfvars`, `*.tfplan` ni dumps.
- No pegar claves en logs, issues o capturas.
- Al rotar, cambia todos los extremos (sección 2) y verifica el callback.
- Si una clave se filtró: rótala primero, investiga después.

---

## 7. Mantenimiento del runbook

- **Después de cada incidente**, añade o corrige el playbook con lo que realmente funcionó y la
  fecha. Si el fallo no estaba, crea una sección con el mismo formato.
- Si el incidente revela que una **decisión** era equivocada, no cambies el ADR aceptado: crea uno
  nuevo que lo reemplace (`docs/adr/README.md`).
- Actualiza la tabla de la sección 0 y los nombres de recursos si cambia Terraform.
- Revisa los ⚠️ al menos una vez por trimestre y conviértelos en ✅ cuando los pruebes.
- Si un procedimiento deja de existir (p. ej. cambia el túnel), bórralo: un runbook viejo es peor
  que ninguno.

**Registro de verificaciones**

| Fecha | Qué se verificó | Resultado |
|---|---|---|
| 2026-11-30 | `make help`, health/liveness/readiness, Docker, `terraform output`, colas, Lambda, logs | ✅ |
| 2026-11-30 | Redrive de DLQ, rotación de clave, restauración de backup | ⚠️ no ejecutado |
| 2026-12-02 | Alarmas con `Maximum`/`Sum >= 1`, topic SNS y `set-alarm-state` | ✅ (plan validado; falto aplicar) |
| 2026-12-04 | Grafana: plugin de Loki fijado a 13.2.6 y auto-update apagado; `ChunkLoadError` reproducido y resuelto | ✅ |
| 2026-12-04 | Rate limiting: 5 fallos por cuenta → 429 (180 s) y 10 peticiones/min por IP → 429 con `Retry-After` y CORS | ✅ |
