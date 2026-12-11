/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // Same-origin in dev so no CORS config is needed on the backends.
      '/petclinic': { target: 'http://localhost:9966', changeOrigin: true },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/test/setup.ts',
    // Testing Library prints the page's HTML when a query fails. Keep only the start so the error line stays
    // next to the code frame; raise the number (or run with DEBUG_PRINT_LIMIT=7000) to see more.
    env: { DEBUG_PRINT_LIMIT: '300' },
  },
})
