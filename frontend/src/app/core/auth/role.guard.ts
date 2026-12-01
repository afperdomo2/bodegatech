import { inject } from '@angular/core';
import type { CanActivateFn } from '@angular/router';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import type { UserRole } from '../models/auth.models';

/**
 * Guard de roles para rutas. Lee `route.data['roles']`; si no se declara,
 * basta con estar autenticado. Si el usuario no tiene ninguno de los roles,
 * vuelve al dashboard.
 */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const required = (route.data?.['roles'] as UserRole[] | undefined) ?? [];
  if (required.length === 0 || auth.hasAnyRole(required)) {
    return true;
  }

  return router.createUrlTree(['/dashboard']);
};
