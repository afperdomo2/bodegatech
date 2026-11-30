import { convertToParamMap } from '@angular/router';
import type { ActivatedRoute, ParamMap, Params, Router } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { vi } from 'vitest';
import type { Mock } from 'vitest';
import type { ApiService } from '../app/core/services/api';

/** Mock tipado de `ApiService`; cada verbo es un `vi.fn()` sin implementación. */
export function mockApiService() {
  return {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    patch: vi.fn(),
    delete: vi.fn(),
  } satisfies Record<keyof ApiService, Mock>;
}

/** Router + ActivatedRoute falsos para páginas que sincronizan tabla con la URL. */
export interface RouterQueryStub {
  router: Router;
  route: ActivatedRoute;
  /** Emite nuevos query params y actualiza el `snapshot`. */
  setParams: (params: Params) => void;
  snapshots: ParamMap[];
}

export function mockRouterQuery(initial: Params = {}): RouterQueryStub {
  const params$ = new BehaviorSubject<ParamMap>(convertToParamMap(initial));
  const snapshots: ParamMap[] = [params$.value];

  const router = {
    navigate: vi.fn().mockResolvedValue(true),
    createUrlTree: vi.fn(),
    serializeUrl: vi.fn(),
  } as unknown as Router;

  const route = {
    queryParamMap: params$.asObservable(),
    snapshot: {
      paramMap: convertToParamMap({}),
      queryParamMap: params$.value,
    },
  } as unknown as ActivatedRoute;

  return {
    router,
    route,
    setParams: (params: Params) => {
      const paramMap = convertToParamMap(params);
      snapshots.push(paramMap);
      (route.snapshot as { queryParamMap: ParamMap }).queryParamMap = paramMap;
      params$.next(paramMap);
    },
    snapshots,
  };
}
