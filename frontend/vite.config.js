import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// /api goes to the Spring Boot backend, so the browser never needs CORS or to reach S3 itself.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
});
