# ADR-0003: Subida directa a S3 con presigned URLs

- **Estado:** Aceptada
- **Fecha:** 2026-11-30 (reconstruido a posteriori)
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [`../architecture.md`](../architecture.md), `module/product/service/ProductImageService.java`, `config/AwsS3Config.java`

## Contexto

La SPA sube imágenes de producto. El backend no debe recibir binarios ni, mucho menos, distribuir
credenciales AWS al navegador. Además, las imágenes se procesan de forma asíncrona: una Lambda
genera las variantes WebP, publica el resultado en SQS (con DLQ) y notifica al backend.

Restricciones:

- El navegador solo puede hablar HTTP; no tiene credenciales AWS.
- El bucket no debe ser escribible públicamente.
- El backend necesita saber qué imagen corresponde a qué producto antes de que exista el objeto.

## Decisión

«El backend firma URLs de subida (`S3Presigner`) y el navegador hace `PUT` directo a S3. Después
confirma al backend, que registra la imagen. La lectura de `products/*` es pública; la escritura,
nunca.»

Flujo:

1. `POST /api/products/{productId}/images/presigned` → devuelve URLs firmadas con expiración
   (`aws.presigned-url-expiration-minutes`).
2. El navegador sube cada archivo a S3 con `PUT`.
3. `POST /api/products/{productId}/images/confirm` registra las claves en la base de datos.
4. S3 → SQS → Lambda genera WebP; Lambda llama a
   `PATCH /api/product-images/{imageId}/processed` con el header `X-Internal-Api-Key`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Proxy multipart por el backend | El backend controla y valida el binario | Consume memoria/ancho de banda del servidor; límites de tamaño; más lento | El objetivo era descargar al backend |
| Credenciales AWS en el navegador (Cognito Identity) | Subida directa con SDK | Gestión de identidades y permisos por usuario; superficie de ataque mayor | Complejidad desproporcionada |
| Bucket público de escritura | Trivial | Cualquiera puede escribir y borrar | Riesgo inaceptable |
| Presigned URLs (elegida) | El navegador sube directo; el backend firma sin ver el binario | Requiere CORS en el bucket y conectividad a S3 | — |

## Consecuencias

- **Positivas:** el backend no transporta imágenes; las credenciales AWS nunca salen del servidor;
  la subida escala con S3.
- **Negativas / deuda asumida:**
  - El bucket necesita CORS para el origen de la SPA y lectura pública solo en `products/*`.
  - La URL firmada caduca: si el usuario tarda, hay que pedir otra.
  - El backend no inspecciona el contenido subido; confía en el `Content-Type` declarado. La
    validación real depende del procesamiento posterior.
  - El callback de Lambda usa una **API key compartida** (`X-Internal-Api-Key`), sin identidad por
    cliente ni rotación automática. Es simple para máquina→máquina, pero es deuda de seguridad.
- **Neutras:** las variantes WebP viven en el mismo bucket; el backend solo guarda claves, no
  binarios.

## Referencias

- [`../architecture.md` → Integraciones AWS](../architecture.md#-integraciones-aws)
- [`../../terraform/README.md`](../../terraform/README.md)
- [`../deployment.md`](../operations/deployment.md)
