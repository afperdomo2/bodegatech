## Resumen

<!-- Qué cambia y por qué. Enlaza el issue si existe: Closes #123 -->

> Si este PR va a `main`, su rama de origen debe ser `develop`. El check `only-from-develop` lo exige.

## Tipo de cambio

- [ ] `feat` — funcionalidad nueva
- [ ] `fix` — corrección de bug
- [ ] `docs` — documentación
- [ ] `test` — tests
- [ ] `refactor` — cambio interno sin alterar comportamiento
- [ ] `chore` / `ci` — build, dependencias, configuración

## Cómo probarlo

<!-- Pasos para verificar el cambio. Si hay UI, incluye capturas. -->

1.
2.

## Checklist

- [ ] `make test` en verde (o explico por qué no aplica).
- [ ] Si este PR va a `main`, viene de `develop`.
- [ ] La lógica nueva trae su test.
- [ ] Hay migración Liquibase si cambió una entidad.
- [ ] Actualicé `docs/backend/testing.md` / `docs/frontend/testing.md` si cambió el inventario.
- [ ] Registré un ADR si es una decisión de arquitectura.
- [ ] Actualicé `RUNBOOK.md` si hay un procedimiento de incidente nuevo.
- [ ] No incluí secretos (`.env`, `*.tfvars`, claves, dumps).
- [ ] El CI está en verde.

## Notas para el revisor

<!-- Decisiones, riesgos, deuda asumida o partes que conviene mirar con lupa. -->
