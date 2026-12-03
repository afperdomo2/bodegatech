# ADR-0022: Alertas de CloudWatch con SNS y umbrales por evento

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0003](0003-presigned-urls-para-subida-de-imagenes.md) (flujo de imágenes)

## Contexto

El módulo `image-processing` creaba dos alarmas de CloudWatch (`image-dlq-messages-high` e
`image-processor-errors-high`) pero las dejaba con `alarm_actions = []` porque la única vía era
`sns_topic_arn`, una variable que nunca se rellenaba. En la práctica teníamos telemetría sin
notificación: la DLQ de dev acumuló mensajes de imágenes que agotaron el timeout del callback y
nadie se enteró hasta revisarla a mano.

Además los umbrales estaban pensados para tráfico alto y no para este flujo, donde la Lambda
procesa **una imagen por invocación** (`batch_size = 1`):

- DLQ: `Average > 5` en 5 minutos. Un mensaje que aparece y se consume dentro del periodo diluye
  la media y no dispara.
- Errores: `Sum > 10` en 5 minutos con 2 periodos de evaluación. Hacen falta 11 fallos para que
  suene.

## Decisión

«El módulo crea su propio topic SNS y una suscripción por email a partir de `alarm_emails`, y
las alarmas pasan a dispararse con un solo evento: DLQ `Maximum >= 1` y errores `Sum >= 1` en 5
minutos.»

Un topic por entorno y N suscripciones: añadir un destinatario es añadir un email a la lista, no
crear otro topic. Los umbrales quedan expuestos como `alarm_dlq_threshold` y
`alarm_errors_threshold` con valor por defecto `1`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Suscripción SMS | Aviso inmediato al móvil | Coste por mensaje, número en formato E.164 y posible sandbox de SMS | Se puede añadir después sobre el mismo topic |
| SNS → AWS Chatbot (Slack) | Alertas en el canal del equipo | Requiere autorizar el workspace y mantener el conector | Más piezas de las necesarias para dev |
| SNS → Lambda → Telegram/Discord | Control total del formato | Una Lambda extra que mantener y otra cosa que puede fallar | Sobredimensionado |
| Mantener solo la consola de AWS | Cero infraestructura | Es lo que ya fallaba: nadie mira | Descartado |
| Alarmas sin destinatario y un cron que lea la DLQ | Sin SNS | Sigue requiriendo un vigilante externo | Peor que SNS |

## Consecuencias

- **Positivas:**
  - Un solo fallo genera aviso: una imagen atascada deja de ser invisible.
  - `Maximum` en la DLQ cuenta cualquier mensaje visible dentro del periodo, aunque se consuma.
  - La configuración queda en Terraform y se reproduce en cualquier entorno.
- **Negativas / deuda asumida:**
  - La suscripción por email queda en `PendingConfirmation` hasta que el destinatario pulsa el
    enlace del correo de AWS; Terraform no puede confirmarla.
  - El email es un dato personal: vive en `terraform.tfvars` (gitignored), no en el repo.
  - Con umbral `1`, dev notifica ruido esperable (pruebas, imágenes corruptas). Es deliberado:
    se prefiere ruido a silencio, y los umbrales son parametrizables por entorno.
- **Neutras:**
  - El coste es despreciable: SNS por email está dentro del uso gratuito para este volumen.
  - Sigue sin haber dashboard ni trazas (X-Ray): fuera del alcance de este ADR.

## Referencias

- [`terraform/README.md`](../../terraform/README.md) — sección Monitoring y comandos de SNS.
- [`RUNBOOK.md`](../../RUNBOOK.md) — «Alertas de CloudWatch (dev)» y playbook de la DLQ.
- [`../architecture.md`](../architecture.md) — sección Observabilidad.
