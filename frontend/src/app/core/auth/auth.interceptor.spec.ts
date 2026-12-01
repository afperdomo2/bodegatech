import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { environment } from '../../../environments/environment';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let router: { url: string; navigate: ReturnType<typeof vi.fn> };
  let auth: { clearSession: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    router = { url: '/dashboard', navigate: vi.fn() };
    auth = { clearSession: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router },
        { provide: AuthService, useValue: auth },
      ],
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  it('añade withCredentials a las peticiones de la API', () => {
    http.get(`${environment.apiUrl}/products`).subscribe();

    const request = httpMock.expectOne(`${environment.apiUrl}/products`);
    expect(request.request.withCredentials).toBe(true);
    request.flush({});
  });

  it('añade el header CSRF en métodos mutantes', () => {
    document.cookie = 'XSRF-TOKEN=token-123; path=/';

    http.post(`${environment.apiUrl}/products`, { name: 'Producto' }).subscribe();

    const request = httpMock.expectOne(`${environment.apiUrl}/products`);
    expect(request.request.withCredentials).toBe(true);
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('token-123');
    request.flush({});
  });

  it('no modifica peticiones que no van a la API, como S3', () => {
    http.put('https://s3.amazonaws.com/bucket/image.jpg', 'body').subscribe();

    const request = httpMock.expectOne('https://s3.amazonaws.com/bucket/image.jpg');
    expect(request.request.withCredentials).toBe(false);
    expect(request.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    request.flush({});
  });

  it('ante un 401 limpia la sesión y redirige al login', () => {
    http.get(`${environment.apiUrl}/products`).subscribe({ error: () => undefined });

    httpMock
      .expectOne(`${environment.apiUrl}/products`)
      .flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(auth.clearSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { returnUrl: '/dashboard', reason: 'expired' },
    });
  });

  it('no redirige ante un 401 de los endpoints de autenticación', () => {
    http.get(`${environment.apiUrl}/auth/me`).subscribe({ error: () => undefined });

    httpMock
      .expectOne(`${environment.apiUrl}/auth/me`)
      .flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(auth.clearSession).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });
});
