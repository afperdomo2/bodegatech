# ADR-0036: Entorno staging con state separado

- **Estado:** Aceptada
- **Fecha:** 2026-12-05
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0008](0008-flujo-de-ramas-develop-y-main.md), [ADR-0023](0023-imagenes-docker-y-perfil-staging.md), [`../../terraform/README.md`](../../terraform/README.md)

## Contexto

La infraestructura AWS solo tenía dos root modules: `dev` y `prod`. `dev` es el entorno de
trabajo local detrás de un túnel y `prod` todavía no tiene backend desplegado. Faltaba un
entorno intermedio donde validar cambios de infraestructura con las reglas de producción
(`force_destroy = false`, retención de logs, CORS de un dominio real) antes de tocar `prod`.

El módulo `image-processing` ya acepta `environment = "staging"` en su validación, así que
crear el entorno no exige cambios en el módulo compartido. La cuenta AWS está en el plan
gratuito de la nueva experiencia de AWS, que no soporta AWS Organizations: no es posible
separar entornos en cuentas distintas.

## Decisión

«Añadimos un tercer root module, `terraform/environments/staging`, que reutiliza el módulo
`image-processing`, usa su propio state (`staging/terraform.tfstate`) y replica la configuración
de `prod` con retención de logs y coste de staging. No se toca `dev` ni `prod`.»

- `environment = "staging"` y `force_destroy = false` (igual que prod).
- `log_retention_days = 14` y `alarm_emails = []` hasta la fase de hosting.
- `backend_api_url` es un placeholder: la app todavía no está desplegada.
- El hosting de la aplicación (ECS Fargate, ALB, RDS) se decide en un ADR posterior.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Reutilizar `dev` como staging | Cero infraestructura nueva | `force_destroy = true`, CORS de localhost y logs de 14 días no representan prod | No valida reglas de producción |
| Terraform workspaces sobre un root | Menos carpetas | Un solo backend y state compartido; un error de workspace afecta a otro entorno | Blast radius y plan menos legible |
| Una cuenta AWS por entorno | Aislamiento máximo | El plan gratuito no soporta AWS Organizations | No disponible |
| Añadir staging y hosting en el mismo cambio | Un solo despliegue | Mezcla dos decisiones y bloquea staging hasta tener ALB/RDS | Demasiado alcance para una iteración |

## Consecuencias

- **Positivas:** staging queda aislado por state y por nombres de recurso; se puede destruir sin
  tocar dev/prod; el coste es de céntimos al mes mientras no haya tráfico.
- **Negativas / deuda asumida:**
  - Sin backend desplegado, la Lambda de staging no puede entregar callbacks; no se deben subir
    imágenes hasta la fase de hosting.
  - Al usar `force_destroy = false`, destruir staging exige vaciar el bucket antes.
  - `internal_api_key` y `backend_api_url` son placeholders hasta la fase de hosting.
- **Neutras:** el módulo `image-processing` y los root modules `dev`/`prod` no cambian.

## Referencias

- [`../../terraform/README.md`](../../terraform/README.md) — estructura, variables y despliegue
- [`../operations/deployment.md`](../operations/deployment.md) — entornos de infraestructura
- [`../../Makefile`](../../Makefile) — targets `tf-*-staging`
