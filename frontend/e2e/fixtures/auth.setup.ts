import { expect, test as setup } from '@playwright/test';
import { ADMIN, OPERATOR, ensureOperator, login } from '../helpers/api';

const ADMIN_STATE = 'e2e/.auth/admin.json';
const OPERATOR_STATE = 'e2e/.auth/operator.json';

setup('crear sesión de administrador', async ({ playwright }) => {
  const request = await playwright.request.newContext();
  try {
    await login(request, ADMIN);
    await request.storageState({ path: ADMIN_STATE });
    expect((await request.storageState()).cookies.length).toBeGreaterThan(0);
  } finally {
    await request.dispose();
  }
});

setup('crear sesión de operador', async ({ playwright }) => {
  const request = await playwright.request.newContext();
  try {
    await ensureOperator(request);
    await login(request, OPERATOR);
    await request.storageState({ path: OPERATOR_STATE });
  } finally {
    await request.dispose();
  }
});
