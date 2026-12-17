import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApiService } from './api';
import { environment } from '../../../environments/environment';

describe('ApiService', () => {
  let service: ApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('prefija la URL base en GET', () => {
    service.get<{ id: string }>('/products').subscribe();

    const req = http.expectOne(`${environment.apiUrl}/products`);
    expect(req.request.method).toBe('GET');
    req.flush({ id: '1' });
  });

  it('prefija la URL base y envía el body en POST', () => {
    const body = { name: 'Laptop' };
    service.post('/products', body).subscribe();

    const req = http.expectOne(`${environment.apiUrl}/products`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('envía cabeceras opcionales en POST', () => {
    service.post('/movements', { name: 'Laptop' }, { 'Idempotency-Key': 'clave-1' }).subscribe();

    const req = http.expectOne(`${environment.apiUrl}/movements`);
    expect(req.request.headers.get('Idempotency-Key')).toBe('clave-1');
    req.flush({});
  });

  it('prefija la URL base y envía el body en PUT', () => {
    const body = { name: 'Laptop' };
    service.put('/products/1', body).subscribe();

    const req = http.expectOne(`${environment.apiUrl}/products/1`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('prefija la URL base y envía el body en PATCH', () => {
    const body = { name: 'Laptop' };
    service.patch('/products/1', body).subscribe();

    const req = http.expectOne(`${environment.apiUrl}/products/1`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('prefija la URL base en DELETE', () => {
    service.delete<void>('/products/1').subscribe();

    const req = http.expectOne(`${environment.apiUrl}/products/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('propaga el body tipado de la respuesta', () => {
    let received: { id: string } | undefined;
    service.get<{ id: string }>('/products/1').subscribe((value) => {
      received = value;
    });

    http.expectOne(`${environment.apiUrl}/products/1`).flush({ id: 'prod-1' });
    expect(received).toEqual({ id: 'prod-1' });
  });

  it('propaga errores HTTP al suscriptor', () => {
    let status: number | undefined;
    service.get('/products/1').subscribe({
      error: (error: { status: number }) => {
        status = error.status;
      },
    });

    http
      .expectOne(`${environment.apiUrl}/products/1`)
      .flush({ detail: 'No encontrado' }, { status: 404, statusText: 'Not Found' });
    expect(status).toBe(404);
  });
});
