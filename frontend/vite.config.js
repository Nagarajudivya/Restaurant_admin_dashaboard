import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// The browser talks only to Vite, which forwards API calls to Spring Boot. Because everything is
// one origin, cookies work without CORS. changeOrigin stays false so the backend sees the same host.
const backend = {
  target: process.env.BACKEND_URL ?? 'http://localhost:8080',
  changeOrigin: false,
}

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: { '/api': backend, '/files': backend },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{js,jsx}'], // tests/e2e belongs to Playwright
    setupFiles: './src/test/setup.js',
  },
})
