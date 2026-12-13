import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Local dev only: the SPA calls relative /api/... and Vite forwards it to Spring Boot.
    // In production Spring Boot serves the SPA itself, so no CORS is needed anywhere.
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
