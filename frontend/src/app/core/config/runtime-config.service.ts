import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import type { RuntimeConfig } from '../models/runtime-config.models';

const CONFIG_FILE = 'config.json';

/**
 * Carga la configuración de despliegue de la SPA en runtime.
 *
 * <p>Lee `config.json` (junto al `index.html`) antes de arrancar la aplicación,
 * de modo que el mismo build sirve para varios entornos. Un archivo ausente o
 * con valores vacíos deja intactos los valores compilados en `environment`.
 */
@Injectable({
  providedIn: 'root',
})
export class RuntimeConfigService {
  private http = inject(HttpClient);

  private config = signal<RuntimeConfig>({
    apiUrl: environment.apiUrl,
    registrationEnabled: environment.registrationEnabled,
  });

  readonly apiUrl = computed(() => this.config().apiUrl);
  readonly registrationEnabled = computed(() => this.config().registrationEnabled);

  /**
   * Descarga `config.json` y aplica los valores válidos.
   *
   * <p>Nunca falla: si el archivo no existe o la red falla, la SPA arranca con
   * los valores del build.
   */
  async load(): Promise<void> {
    const url = new URL(CONFIG_FILE, document.baseURI).toString();

    try {
      const raw = await firstValueFrom(
        this.http.get<Partial<RuntimeConfig> | null>(url, {
          headers: { 'Cache-Control': 'no-cache' },
        }),
      );
      this.config.set(this.merge(raw));
    } catch {
      // Sin config.json se usan los valores compilados.
    }
  }

  private merge(raw: Partial<RuntimeConfig> | null): RuntimeConfig {
    const current = this.config();
    const apiUrl =
      typeof raw?.apiUrl === 'string' && raw.apiUrl.trim() !== ''
        ? raw.apiUrl.trim()
        : current.apiUrl;
    const registrationEnabled =
      typeof raw?.registrationEnabled === 'boolean'
        ? raw.registrationEnabled
        : current.registrationEnabled;

    return { apiUrl, registrationEnabled };
  }
}
