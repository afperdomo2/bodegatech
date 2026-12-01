import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom, map, tap } from 'rxjs';
import { ApiService } from '../services/api';
import type { ApiResponse } from '../models/api.models';
import type { AuthUser, LoginRequest, RegisterRequest } from '../models/auth.models';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private api = inject(ApiService);

  private _user = signal<AuthUser | null>(null);

  readonly user = this._user.asReadonly();
  readonly isAuthenticated = computed(() => this._user() !== null);
  readonly role = computed(() => this._user()?.role ?? null);

  login(request: LoginRequest) {
    return this.api.post<ApiResponse<AuthUser>>('/auth/login', request).pipe(
      tap((response) => this._user.set(response.data)),
      map((response) => response.data),
    );
  }

  register(request: RegisterRequest) {
    return this.api
      .post<ApiResponse<AuthUser>>('/auth/register', request)
      .pipe(map((response) => response.data));
  }

  /**
   * Restaura la sesión al arrancar la SPA. La cookie de sesión es HttpOnly, por
   * eso el estado se reconstruye consultando al servidor.
   */
  async restoreSession(): Promise<void> {
    try {
      const response = await firstValueFrom(this.api.get<ApiResponse<AuthUser>>('/auth/me'));
      this._user.set(response.data);
    } catch {
      this._user.set(null);
    }
  }

  logout() {
    return this.api.post<void>('/auth/logout', {}).pipe(tap(() => this._user.set(null)));
  }

  clearSession(): void {
    this._user.set(null);
  }
}
