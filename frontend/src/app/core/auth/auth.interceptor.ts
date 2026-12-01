import type { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { RuntimeConfigService } from '../config/runtime-config.service';
import { AuthService } from './auth.service';

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

/**
 * Añade credenciales y CSRF a las peticiones de la API.
 *
 * <p>Se aplica solo a la URL de la API configurada en runtime: el PUT directo a
 * S3 no debe recibir cookies de la aplicación. El header XSRF se añade a mano
 * porque el interceptor nativo de Angular solo actúa en same-origin y en
 * desarrollo la API vive en otro puerto.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const apiUrl = inject(RuntimeConfigService).apiUrl();

  if (!request.url.startsWith(apiUrl)) {
    return next(request);
  }

  const isAuthEndpoint = request.url.startsWith(`${apiUrl}/auth/`);
  let authRequest = request.clone({ withCredentials: true });

  if (MUTATING_METHODS.has(request.method)) {
    const csrfToken = readCookie('XSRF-TOKEN');
    if (csrfToken && !authRequest.headers.has('X-XSRF-TOKEN')) {
      authRequest = authRequest.clone({
        setHeaders: { 'X-XSRF-TOKEN': csrfToken },
      });
    }
  }

  return next(authRequest).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !isAuthEndpoint) {
        auth.clearSession();
        if (!router.url.startsWith('/login')) {
          void router.navigate(['/login'], {
            queryParams: { returnUrl: router.url, reason: 'expired' },
          });
        }
      }
      return throwError(() => error);
    }),
  );
};

function readCookie(name: string): string | null {
  const prefix = `${name}=`;
  const cookie = document.cookie
    .split(';')
    .map((item) => item.trim())
    .find((item) => item.startsWith(prefix));

  if (!cookie) {
    return null;
  }

  const value = cookie.substring(prefix.length);
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}
