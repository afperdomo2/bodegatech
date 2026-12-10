# Documentación — BodegaTech

Mapa de la documentación del proyecto. Si no sabes por dónde empezar, busca tu tarea en la
primera tabla. Cada tema tiene **un documento canónico**; el resto enlaza a él en vez de
copiar su contenido.

## 🚀 Empezar según la tarea

| Si vas a… | Lee primero | Después |
|---|---|---|
| Entender el proyecto | [`../README.md`](../README.md) | [`architecture.md`](architecture.md) |
| Entender la infraestructura AWS (Terraform) | [`../terraform/README.md`](../terraform/README.md) | Diagramas por módulo y entorno |
| Crear o cambiar un endpoint | [`backend/api-conventions.md`](backend/api-conventions.md), [`backend/README.md`](backend/README.md) | [`backend/testing.md`](backend/testing.md) |
| Tocar Spring, JPA o seguridad | [`backend/README.md`](backend/README.md) | [`backend/database.md`](backend/database.md) |
| Crear una página o componente Angular | [`frontend/README.md`](frontend/README.md) | [`frontend/testing.md`](frontend/testing.md) |
| Cambiar el modelo de datos | [`backend/database.md`](backend/database.md) | [`backend/README.md`](backend/README.md) |
| Configurar o desplegar | [`operations/configuration.md`](operations/configuration.md), [`operations/deployment.md`](operations/deployment.md) | [`../RUNBOOK.md`](../RUNBOOK.md) |
| Diagnosticar un incidente | [`../RUNBOOK.md`](../RUNBOOK.md) | [`operations/deployment.md`](operations/deployment.md) |
| Entender una decisión | [`adr/README.md`](adr/README.md) | [`architecture.md`](architecture.md) |
| Contribuir | [`../CONTRIBUTING.md`](../CONTRIBUTING.md) | [`../AGENTS.md`](../AGENTS.md) |

## 🗂 Mapa

```text
docs/
├── README.md                 ← este mapa
├── architecture.md           ← visión general, stack, flujos, AWS, observabilidad
├── backend/
│   ├── README.md             ← Spring Boot, JPA, seguridad, patrones
│   ├── database.md           ← modelo, tablas, índices, migraciones
│   ├── api-conventions.md    ← contrato REST, errores, paginación, DTOs
│   └── testing.md            ← tests, cobertura y deuda del backend
├── frontend/
│   ├── README.md             ← Angular, signals, Tailwind, UI, patrones
│   └── testing.md            ← tests Vitest, E2E y cobertura del frontend
├── operations/
│   ├── configuration.md      ← variables, defaults, secretos, perfiles
│   └── deployment.md         ← build, Docker, health, logs, CI
├── adr/                      ← decisiones de arquitectura
└── images/                   ← diagramas y capturas
```

## 🎯 Fuente de verdad por tema

| Tema | Documento canónico | Documentos relacionados |
|---|---|---|
| Arquitectura general, stack, flujos, AWS | [`architecture.md`](architecture.md) | [`../README.md`](../README.md) |
| Backend Spring Boot, JPA, seguridad | [`backend/README.md`](backend/README.md) | [`architecture.md`](architecture.md) |
| Modelo de datos y migraciones | [`backend/database.md`](backend/database.md) | [`backend/README.md`](backend/README.md) |
| Contrato REST y DTOs | [`backend/api-conventions.md`](backend/api-conventions.md) | [`backend/README.md`](backend/README.md) |
| Testing backend | [`backend/testing.md`](backend/testing.md) | [`backend/README.md`](backend/README.md) |
| Frontend Angular y UI | [`frontend/README.md`](frontend/README.md) | [`architecture.md`](architecture.md) |
| Testing frontend | [`frontend/testing.md`](frontend/testing.md) | [`frontend/README.md`](frontend/README.md) |
| Configuración y secretos | [`operations/configuration.md`](operations/configuration.md) | [`operations/deployment.md`](operations/deployment.md) |
| Despliegue y operación | [`operations/deployment.md`](operations/deployment.md) | [`../RUNBOOK.md`](../RUNBOOK.md) |
| Incidentes | [`../RUNBOOK.md`](../RUNBOOK.md) | [`operations/deployment.md`](operations/deployment.md) |
| Decisiones de arquitectura | [`adr/README.md`](adr/README.md) | [`architecture.md`](architecture.md) |

## 📐 Convenciones

- **Un tema, un documento canónico.** Si otro documento necesita el detalle, enlaza; no lo
  copies.
- **Los ADR explican el porqué.** Si un ADR y otro documento discrepan sobre el motivo de una
  decisión, manda el ADR.
- **El código manda sobre la documentación descriptiva** cuando hay discrepancia: si cambia el
  contrato, actualiza el documento en el mismo PR.
- **Los documentos operativos** (`RUNBOOK.md`, `CONTRIBUTING.md`) viven en la raíz porque se
  consultan en momentos concretos, no como referencia diaria.
- **Las imágenes** viven en `images/`; las fuentes HTML de los diagramas, en `images/src/`.

## 🛠 Mantenimiento

```bash
make docs-check     # enlaces relativos, índice y numeración de ADR
```

- `make docs-check` se ejecuta también en CI.
- Al mover o renombrar un documento, actualiza este índice y los enlaces del resto del
  repositorio.
- Al añadir un documento nuevo, añádelo al mapa y a la tabla de fuente de verdad.
- Al cerrar una decisión, crea el ADR con `make adr TITLE="..."` y añádelo a
  [`adr/README.md`](adr/README.md).
