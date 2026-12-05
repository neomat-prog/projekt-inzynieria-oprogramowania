import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// In development /api is proxied to the backend on :8080; in Docker NGINX serves both on one origin.
// `vite build --mode pages` builds for GitHub Pages (project site, API at VITE_API_URL).
export default defineConfig(({ mode }) => ({
  base: mode === 'pages' ? '/projekt-inzynieria-oprogramowania/' : '/',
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
}));
