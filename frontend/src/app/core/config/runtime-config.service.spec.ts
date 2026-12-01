import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { RuntimeConfigService } from './runtime-config.service';

describe('RuntimeConfigService', () => {
  let service: RuntimeConfigService;
  let httpMock: HttpTestingController;

  const configUrl = (): string => new URL('config.json', document.baseURI).toString();

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(RuntimeConfigService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('arranca con los valores compilados en environment', () => {
    expect(service.apiUrl()).toBe(environment.apiUrl);
    expect(service.registrationEnabled()).toBe(environment.registrationEnabled);
  });

  it('sobrescribe los valores con config.json', async () => {
    const loading = service.load();

    const request = httpMock.expectOne(configUrl());
    expect(request.request.method).toBe('GET');
    request.flush({ apiUrl: 'https://api.example.com/api', registrationEnabled: false });
    await loading;

    expect(service.apiUrl()).toBe('https://api.example.com/api');
    expect(service.registrationEnabled()).toBe(false);
  });

  it('ignora apiUrl vacía y registrationEnabled que no es booleano', async () => {
    const loading = service.load();

    httpMock.expectOne(configUrl()).flush({ apiUrl: '   ', registrationEnabled: 'si' });
    await loading;

    expect(service.apiUrl()).toBe(environment.apiUrl);
    expect(service.registrationEnabled()).toBe(environment.registrationEnabled);
  });

  it('conserva los valores compilados si config.json no existe', async () => {
    const loading = service.load();

    httpMock.expectOne(configUrl()).flush('not found', { status: 404, statusText: 'Not Found' });
    await loading;

    expect(service.apiUrl()).toBe(environment.apiUrl);
    expect(service.registrationEnabled()).toBe(environment.registrationEnabled);
  });
});
