import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom, map, tap } from 'rxjs';
import { ApiService } from '../services/api';
import type { ApiResponse } from '../models/api.models';
import { ROLE_PERMISSIONS, type Permission } from './permissions';
import type {
  AuthUser,
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  UpdateProfileRequest,
  UserRole,
} from '../models/auth.models';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private api = inject(ApiService);

  private _user = signal<AuthUser | null>(null);

  readonly user = this._user.asReadonly();
  readonly isAuthenticated = computed(() => this._user() !== null);
  readonly roles = computed(() => this._user()?.roles ?? []);
  readonly isAdmin = computed(() => this.roles().includes('ADMIN'));

  private readonly permissions = computed(
    () => new Set(this.roles().flatMap((role) => ROLE_PERMISSIONS[role] ?? [])),
  );

  hasAnyRole(roles: readonly UserRole[]): boolean {
    return roles.some((role) => this.roles().includes(role));
  }

  /**
   * Indica si el usuario actual puede ejecutar una acción de la UI.
   * El backend valida el permiso de nuevo; esto solo evita mostrar acciones inválidas.
   */
  can(permission: Permission): boolean {
    return this.permissions().has(permission);
  }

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

  /**
   * Actualiza el nombre del usuario y refleja la respuesta en el estado global.
   */
  updateProfile(request: UpdateProfileRequest) {
    return this.api.patch<ApiResponse<AuthUser>>('/auth/me', request).pipe(
      tap((response) => this._user.set(response.data)),
      map((response) => response.data),
    );
  }

  /**
   * Cambia la contraseña del usuario autenticado. La sesión actual se conserva.
   */
  changePassword(request: ChangePasswordRequest) {
    return this.api.patch<void>('/auth/password', request);
  }

  clearSession(): void {
    this._user.set(null);
  }
}
