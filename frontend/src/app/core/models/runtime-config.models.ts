/**
 * Configuración que la SPA puede sobrescribir en runtime desde `config.json`.
 *
 * <p>Los valores vacíos o `null` se ignoran y se conservan los del build
 * (`environment.ts` / `environment.prod.ts`).
 */
export interface RuntimeConfig {
  apiUrl: string;
  registrationEnabled: boolean;
}
