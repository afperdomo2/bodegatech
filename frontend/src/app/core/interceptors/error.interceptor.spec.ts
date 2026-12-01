import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { errorInterceptor } from './error.interceptor';
import type { AppError, ProblemDetail } from '../models/api.models';
import { problemDetail, validationProblem } from '../../../testing/fixtures';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  function triggerError(body: ProblemDetail | null, status: number): AppError {
    let captured: AppError | undefined;
    http.get('/api/products').subscribe({
      error: (error: AppError) => {
        captured = error;
      },
    });

    httpMock.expectOne('/api/products').flush(body, { status, statusText: String(status) });

    if (!captured) {
      throw new Error('El interceptor no emitió un AppError');
    }
    return captured;
  }

  it('normaliza un 400 con errores por campo', () => {
    const error = triggerError(validationProblem({ name: 'Ya existe' }), 400);

    expect(error.status).toBe(400);
    expect(error.message).toBe('Error de validación');
    expect(error.fieldErrors).toEqual({ name: 'Ya existe' });
  });

  it('normaliza un 409 con datos de negocio', () => {
    const error = triggerError(
      problemDetail({
        status: 409,
        detail: 'Categoría en uso',
        categoryName: 'Electrónica',
        productCount: 4,
      }),
      409,
    );

    expect(error.status).toBe(409);
    expect(error.message).toBe('Categoría en uso');
    expect(error.categoryName).toBe('Electrónica');
    expect(error.productCount).toBe(4);
  });

  it('normaliza un 404 sin campos opcionales', () => {
    const error = triggerError(problemDetail({ status: 404, detail: 'No encontrado' }), 404);

    expect(error).toEqual({ status: 404, message: 'No encontrado' });
    expect(error.fieldErrors).toBeUndefined();
    expect(error.categoryName).toBeUndefined();
  });

  it('normaliza un 500 usando el detail del ProblemDetail', () => {
    const error = triggerError(problemDetail({ status: 500, detail: 'Fallo interno' }), 500);

    expect(error).toEqual({ status: 500, message: 'Fallo interno' });
  });

  it('cae en el mensaje del HttpErrorResponse cuando no hay body', () => {
    const error = triggerError(null, 503);

    expect(error.status).toBe(503);
    expect(error.message.length).toBeGreaterThan(0);
  });
});
