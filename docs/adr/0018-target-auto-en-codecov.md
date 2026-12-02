# ADR-0018: Target de Codecov en `auto` por diferencia de métrica

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** Reemplaza parcialmente el target fijado en ADR-0017

## Contexto

ADR-0017 fijó el status de proyecto de Codecov en `target: 85%` suponiendo que su métrica era
equivalente a la de JaCoCo y Vitest. Tras el primer upload real en `main` se comprobó que no lo es:
Codecov cuenta una línea **parcialmente** cubierta (alguna rama sin cubrir) como no cubierta, y su
`coverage` es `hits / lines` con las parciales fuera de `hits`.

Resultado del commit `64fa9f0` (primer upload en `main`):

| Capa | JaCoCo/Vitest (líneas) | Codecov |
|---|---|---|
| Backend | 95.7% | 91.8% |
| Frontend | 87.8% | 81.7% |
| Combinado | — | 84.3% |

Con `target: 85%` y `threshold: 1%`, el status de proyecto quedaba a 0.3 puntos de fallar en cada
commit, no por una regresión real sino por la diferencia de definición.

## Decisión

«El status de proyecto de Codecov usa `target: auto` con `threshold: 1%`, de modo que mide
regresiones respecto al commit base y no un porcentaje absoluto que no es comparable con los
umbrales de JaCoCo y Vitest.»

Los umbrales absolutos siguen viviendo donde se aplican de verdad: `jacocoTestCoverageVerification`
(85% líneas / 75% ramas) y `coverageThresholds` de Vitest (85% líneas / 75% ramas).

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener `target: 85%` | Coincide con el umbral nominal | Falla por definición, con 0.3 pp de margen | Un status rojo que no representa una regresión real se ignora |
| Target absoluto por flag (92% / 82%) | Refleja la métrica real de cada capa | Números arbitrarios que hay que recalibrar con cada cambio | Más mantenimiento sin más valor |
| Desactivar el status de proyecto | Cero ruido | Se pierde la detección de regresiones | El status sí aporta si mide lo correcto |

## Consecuencias

- **Positivas:**
  - El status de proyecto detecta caídas reales y deja de comparar métricas incompatibles.
  - Los umbrales absolutos se quedan en JaCoCo y Vitest, que es donde se ejecutan los tests.
- **Negativas / deuda asumida:**
  - El badge de Codecov (91.8% / 81.7%) seguirá siendo inferior a las cifras de JaCoCo/Vitest; hay
    que documentarlo para que no parezca una discrepancia.
- **Neutras:**
  - `patch` sigue siendo informativo; nada de esto está en branch protection.

## Referencias

- ADR-0017: publicación de cobertura en Codecov con OIDC.
- [Commit coverage totals](https://docs.codecov.com/reference/repos_totals_retrieve)
- [Commit status](https://docs.codecov.com/docs/commit-status)
