import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The browser talks only to Vite (http://localhost:5173). Vite forwards every /api call
// to Spring Boot, so page and API share ONE origin: the HttpOnly accessToken cookie and the
// XSRF-TOKEN cookie are first-party cookies and no CORS configuration is needed.
// Backend on another port?  API_TARGET=http://localhost:8081 npm run dev
const API_TARGET = process.env.API_TARGET ?? 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': API_TARGET,
    },
  },
  preview: {
    proxy: {
      '/api': API_TARGET,
    },
  },
});
