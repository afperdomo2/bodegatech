import { expect, type APIRequestContext, type Page } from '@playwright/test';

/** URL de la API; en CI la levanta el workflow y en local `make test-e2e`. */
export const API_URL = process.env['E2E_API_URL'] ?? 'http://localhost:8080';

export const ADMIN = {
  name: 'E2E Admin',
  email: process.env['E2E_ADMIN_EMAIL'] ?? 'e2e-admin@bodegatech.local',
  password: process.env['E2E_ADMIN_PASSWORD'] ?? 'E2eAdmin123!',
} as const;

export const OPERATOR = {
  name: 'E2E Operador',
  email: process.env['E2E_OPERATOR_EMAIL'] ?? 'e2e-operador@bodegatech.local',
  password: process.env['E2E_OPERATOR_PASSWORD'] ?? 'E2eOperador123!',
} as const;

/** Datos deterministas del seed de desarrollo (`V20261201003__seed_dev_data.sql`). */
export const SEED = {
  productId: '50000000-0000-4000-8000-000000000001',
  productSku: 'AGU-BEB-0001',
  productName: 'Agua Mineral 600 ml',
  categoryId: '20000000-0000-4000-8000-000000000001',
  unitId: '10000000-0000-4000-8000-000000000001',
  supplierId: '30000000-0000-4000-8000-000000000001',
  warehouseId: '40000000-0000-4000-8000-000000000001',
  warehouseCode: 'BOD-01',
  warehouseName: 'Bodega Principal',
  warehouseLocation: 'Zona Industrial Norte, Bogotá',
} as const;

export interface Credentials {
  email: string;
  password: string;
}

export interface CreatedProduct {
  id: string;
  name: string;
  sku: string;
}

interface ApiEnvelope<T> {
  success: boolean;
  message?: string;
  data: T;
}

type JsonObject = Record<string, string | number | boolean | null>;

/** Inicia sesión y deja la cookie de sesión en el contexto de peticiones. */
export async function login(request: APIRequestContext, credentials: Credentials): Promise<void> {
  const response = await request.post(`${API_URL}/api/auth/login`, {
    data: {
      email: credentials.email,
      password: credentials.password,
      rememberMe: false,
    },
  });
  const body = await response.text();
  expect(response.status(), `Login falló para ${credentials.email}: ${body}`).toBe(200);
}

/**
 * Crea el usuario OPERADOR si no existe.
 *
 * <p>El endpoint devuelve 409 cuando el email ya está registrado; en ese caso
 * se reutiliza la cuenta existente.
 */
export async function ensureOperator(request: APIRequestContext): Promise<void> {
  const response = await request.post(`${API_URL}/api/auth/register`, {
    data: OPERATOR,
  });
  const body = await response.text();
  expect([201, 409], `Registro del operador falló: ${body}`).toContain(response.status());
}

/**
 * Ejecuta una petición autenticada a la API desde el contexto del navegador.
 *
 * <p>Añade `X-XSRF-TOKEN` (leído de la cookie) porque el navegador de Playwright
 * no pasa por el interceptor de Angular.
 */
export async function apiMutate(
  page: Page,
  method: 'POST' | 'PATCH' | 'DELETE',
  path: string,
  data?: JsonObject,
) {
  const cookies = await page.context().cookies();
  const csrf = cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')?.value;
  const headers: Record<string, string> = {};
  if (csrf) {
    headers['X-XSRF-TOKEN'] = decodeURIComponent(csrf);
  }
  return page.context().request.fetch(`${API_URL}${path}`, { method, data, headers });
}

/** Crea un producto temporal con nombre único y devuelve id, nombre y SKU. */
export async function createProduct(page: Page, suffix: string): Promise<CreatedProduct> {
  const name = `E2E ${suffix}`;
  const response = await apiMutate(page, 'POST', '/api/products', {
    name,
    description: 'Producto temporal creado por la suite E2E',
    salePrice: 1500,
    costPrice: 1000,
    minStock: 1,
    maxStock: 10,
    categoryId: SEED.categoryId,
    unitId: SEED.unitId,
    supplierId: SEED.supplierId,
    barcode: `E2E-${suffix}-${Date.now()}`,
  });
  const body = await response.text();
  expect(response.status(), `No se pudo crear el producto: ${body}`).toBe(201);
  const payload = JSON.parse(body) as ApiEnvelope<CreatedProduct>;
  return payload.data;
}

/** Renombra un producto por API (se usa para comprobar el detalle fresco del modal). */
export async function renameProduct(page: Page, id: string, name: string): Promise<void> {
  const response = await apiMutate(page, 'PATCH', `/api/products/${id}`, { name });
  const body = await response.text();
  expect(response.status(), `No se pudo actualizar el producto: ${body}`).toBe(200);
}

/** Elimina un producto por API. Silencia el 404 por si ya no existe. */
export async function deleteProduct(page: Page, id: string): Promise<void> {
  const response = await apiMutate(page, 'DELETE', `/api/products/${id}`);
  expect([204, 404]).toContain(response.status());
}
