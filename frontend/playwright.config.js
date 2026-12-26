import { defineConfig } from '@playwright/test'
import { BACKEND_PORT, FRONTEND_PORT, URL } from './tests/e2e/ports.js'

/**
 * "npm run test:e2e" starts a temporary database, the backend and the built frontend, runs the
 * tests in Chrome, and stops everything again. The development app can keep running meanwhile.
 */
export default defineConfig({
  testDir: 'tests/e2e',
  fullyParallel: true, // every test registers its own restaurant, so they cannot disturb each other
  workers: 2,
  forbidOnly: Boolean(process.env.CI),
  reporter: [['list'], ['html', { open: 'never' }]],
  timeout: 60_000,
  expect: { timeout: 10_000 }, // longer than two polls of the order pages
  use: {
    baseURL: URL,
    channel: 'chrome', // the installed Google Chrome
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  webServer: [
    {
      command: 'node tests/e2e/start-backend.js',
      url: `http://localhost:${BACKEND_PORT}/actuator/health`,
      timeout: 180_000,
      gracefulShutdown: { signal: 'SIGTERM', timeout: 15_000 }, // lets the script remove the database
      stdout: 'pipe',
    },
    {
      command: `npx vite build --outDir node_modules/.e2e-dist --emptyOutDir && npx vite preview --outDir node_modules/.e2e-dist --port ${FRONTEND_PORT} --strictPort`,
      url: URL,
      env: { BACKEND_URL: `http://localhost:${BACKEND_PORT}` },
    },
  ],
})
