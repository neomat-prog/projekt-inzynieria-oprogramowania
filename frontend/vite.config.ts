import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// In development /api goes to the API gateway on :8080; in Docker NGINX serves both on one origin.
// `vite build --mode pages` builds for GitHub Pages (project site, API at VITE_API_URL).
export default defineConfig(({ mode }) => ({
  base: mode === 'pages' ? '/projekt-inzynieria-oprogramowania/' : '/',
  plugins: [react()],
  // React and MUI alone take about 540 kB; the pages are loaded as separate chunks
  build: { chunkSizeWarningLimit: 600 },
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/setupTests.ts'],
    testTimeout: 20000,
  },
}));
