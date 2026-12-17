# ADR-0021: Alertas de Dependabot sin actualizaciones automáticas

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0008 (flujo `develop` → `main`), `CONTRIBUTING.md`

## Contexto

El repositorio no tenía ninguna automatización de dependencias: ni `dependabot.yml`, ni Renovate, ni
alertas de seguridad. El flujo de trabajo es `feature/* → develop → main`, donde `main` solo acepta
PRs desde `develop` mediante el guard `only-from-develop`, que es además un check obligatorio de
branch protection con `enforce_admins` activo.

Se quería detección temprana de vulnerabilidades **sin** introducir PRs automáticos ni ruido en el
flujo de ramas. Dependabot separa tres funciones:

- **Alerts:** solo avisan de vulnerabilidades conocidas; no abren PRs.
- **Security updates:** abren PRs automáticos para corregir alertas con parche disponible.
- **Version updates:** abren PRs periódicos de actualización; requieren `.github/dependabot.yml`.

La restricción decisiva es que los *security updates* siempre abren el PR contra la rama por defecto
(`main`) y no admiten `target-branch`. Un PR desde `dependabot/**` hacia `main` fallaría
`only-from-develop` y quedaría atascado.

También se comprobó la cobertura del dependency graph: `frontend/pnpm-lock.yaml` aporta dependencias
directas y transitivas, mientras que Gradle no tiene lockfile y resuelve sus transitivas en tiempo de
build, por lo que el análisis estático solo cubre las directas de `build.gradle`. Las transitivas de
Spring Boot quedarían fuera de los checks de vulnerabilidad salvo que se active la *automatic
dependency submission*, que esta decisión no incluye.

## Decisión

«Activamos únicamente Dependabot alerts en `bodegatech`; no activamos security updates, no
habilitamos version updates y no añadimos `dependabot.yml`.»

Las alertas se consultan en la pestaña **Security and quality**. El correo es una preferencia
personal: GitHub envía email inmediato solo para severidad *critical* o *high*, permite digest
semanal o se puede desactivar sin apagar las alertas. Al activarlas no se notifican las
vulnerabilidades que ya existían; solo las nuevas.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Alerts + security updates | Arreglo automático de lo vulnerable | Los PRs van a `main` desde `dependabot/**` y el guard los bloquea; PRs atascados | Incompatible con `only-from-develop` |
| Alerts + version updates con `target-branch: develop` | PRs de mantenimiento dirigidos a `develop`, sin tocar el guard | Requiere `dependabot.yml`, genera PRs periódicos y consume CI; no era el objetivo | Se quiere solo aviso, no mantenimiento automático |
| Renovate en lugar de Dependabot | Permite PRs contra `develop`, incluidos avisos de vulnerabilidad, y agrupación avanzada | App de terceros con escritura, onboarding y configuración extra | Sobredimensionado para "solo avisar" |
| Alerts solo (elegida) | Aviso temprano, cero PRs, cero CI, gratis y reversible | Sin arreglo automático; cobertura parcial (ver Consecuencias) | — |

## Consecuencias

- **Positivas:**
  - Detección temprana de CVEs en dependencias sin abrir PRs ni ejecutar workflows.
  - No interfiere con el guard de ramas, con branch protection ni con `release.yml`.
  - Coste cero: las alertas son gratuitas y, al no haber PRs, no se consumen minutos de Actions.
  - Se puede desactivar en cualquier momento desde Settings.
- **Negativas / deuda asumida:**
  - Solo se escanea la rama por defecto (`main`); una dependencia que entre solo en `develop` no
    avisa hasta que se mergea.
  - En backend solo se cubren las dependencias directas de `build.gradle`; las transitivas de Spring
    Boot (Tomcat, Jackson, Hibernate…) no se comprueban hasta habilitar *automatic dependency
    submission* o una acción de `dependency-submission` en el CI.
  - Sin arreglo automático: la corrección se hace a mano en `develop` y sigue el flujo normal.
  - Solo detecta vulnerabilidades revisadas en la GitHub Advisory Database, no problemas de
    compatibilidad, licencias ni versiones desactualizadas sin CVE.
- **Neutras:**
  - No existe `dependabot.yml`. Si algún día se quieren version updates, se añadirá en `main` con
    `target-branch: develop`.
  - Las notificaciones son preferencia de cada persona, no configuración del repositorio.
  - Terraform y las imágenes Docker no generan alertas de vulnerabilidad por esta vía.

## Referencias

- [Dependabot alerts](https://docs.github.com/en/code-security/dependabot/dependabot-alerts/about-dependabot-alerts)
- [Notificaciones de Dependabot alerts](https://docs.github.com/en/code-security/dependabot/dependabot-alerts/configuring-notifications-for-dependabot-alerts)
- [Dependabot security updates](https://docs.github.com/en/code-security/concepts/supply-chain-security/dependabot-security-updates)
- [Referencia de `dependabot.yml`](https://docs.github.com/en/code-security/reference/supply-chain-security/dependabot-options-reference)
- [Ecosistemas soportados por el dependency graph](https://docs.github.com/en/code-security/reference/supply-chain-security/dependency-graph-supported-package-ecosystems)
- ADR-0008: flujo de ramas `develop` → `main`.
