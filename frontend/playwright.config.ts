import { defineConfig } from '@playwright/test';

/**
 * E2E tests run against the dev servers:
 *   backend: cd backend && mvn spring-boot:run   (port 8080)
 *   frontend: cd frontend && npm run dev          (port 5173, proxies /api)
 */
export default defineConfig({
  testDir: './e2e',
  timeout: 90_000,
  fullyParallel: false,
  workers: 1,
  use: {
    baseURL: 'http://localhost:5173',
    headless: true,
    viewport: { width: 1600, height: 900 },
  },
});
