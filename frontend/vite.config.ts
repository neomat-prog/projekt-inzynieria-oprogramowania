import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// In development /api is proxied to the backend on :8080; in Docker NGINX serves both on one origin.
export default defineConfig({
  plugins: [react()],
  // ponytail: React + MUI core alone are ~540 kB; pages are lazy chunks. Raise again only if pages grow into it.
  build: { chunkSizeWarningLimit: 600 },
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/setupTests.ts'],
  },
});
