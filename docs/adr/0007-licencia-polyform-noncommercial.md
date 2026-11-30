# ADR-0007: Licencia PolyForm Noncommercial 1.0.0

- **Estado:** Aceptada
- **Fecha:** 2026-11-30
- **Decisores:** Andrés Felipe Perdomo
- **Relacionado:** [`../../LICENSE.md`](../../LICENSE.md), [`../../CONTRIBUTING.md`](../../CONTRIBUTING.md), [`../../README.md`](../../README.md)

## Contexto

El repositorio es público en GitHub y no tenía licencia, lo que en la práctica significa **todos
los derechos reservados**: cualquiera puede leer el código, pero nadie tiene permiso legal para
usarlo.

La intención del autor es permitir que otras personas **clonen, usen, modifiquen y compartan** el
proyecto, pero **no comercializarlo** (ni venderlo ni explotarlo comercialmente). Esa combinación no
existe en las licencias aprobadas por la OSI: todas las licencias open source permiten el uso
comercial.

## Decisión

«El proyecto se distribuye bajo **PolyForm Noncommercial 1.0.0**, con el texto completo en
`LICENSE.md` y un `Required Notice` de copyright. El uso comercial requiere una licencia aparte
otorgada por el autor.»

- La licencia concede uso, modificación y distribución para fines no comerciales.
- El aviso `Required Notice: Copyright (c) 2026 Andrés Felipe Perdomo` debe acompañar a cualquier
  copia o trabajo derivado.
- Las contribuciones se aceptan bajo la misma licencia (ver `CONTRIBUTING.md`).

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| MIT o Apache-2.0 | Estándar, OSI, muy conocidas | Permiten vender y cerrar el código derivado | No cumple «no comercializar» |
| AGPL-3.0 | Open source real; obliga a liberar cambios si se ofrece como servicio | Permite cobrar por el software | No impide la venta |
| CC BY-NC 4.0 | Prohíbe el uso comercial; muy difundida | Creative Commons **no la recomienda para software**: sin concesión explícita de patentes y con conceptos poco claros para código | Ambigüedad legal |
| Sin licencia | Cero trabajo | Todos los derechos reservados: nadie puede usarlo legalmente | Contradice el objetivo |
| Business Source License (BUSL) | Source-available con transición a open source | Parámetros y fecha de cambio que mantener; más compleja de explicar | Sobredimensionada para este proyecto |
| **PolyForm Noncommercial 1.0.0** (elegida) | Lenguaje claro, pensada para software, uso/modificación/distribución no comercial | No es OSI; GitHub la muestra como «Other»; excluye también el uso comercial interno de empresas | — |

## Consecuencias

- **Positivas:** el código puede usarse y aprenderse libremente; se reserva la explotación comercial;
  el texto es corto y legible sin abogado.
- **Negativas / deuda asumida:**
  - **No es open source** según la OSI: es *source-available*. Hay que decirlo así para no generar
    expectativas.
  - Una empresa con ánimo de lucro **no puede** usarlo ni internamente para su negocio, aunque no lo
    venda. Si eso cambia, se necesitará otra licencia o un permiso comercial.
  - GitHub no mostrará la etiqueta «Open Source»; aparecerá como licencia «Other».
  - Cambiar de licencia no revoca los derechos ya concedidos sobre versiones publicadas: solo aplica
    hacia adelante.
- **Neutras:** el copyright sigue siendo del autor; la licencia no transfiere titularidad. Para uso
  comercial hay un contacto público en `README.md` y `CONTRIBUTING.md`.

## Referencias

- [PolyForm Noncommercial 1.0.0](https://polyformproject.org/licenses/noncommercial/1.0.0/)
- [`../../LICENSE.md`](../../LICENSE.md)
- [`../../CONTRIBUTING.md`](../../CONTRIBUTING.md)
