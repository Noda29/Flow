import { fileURLToPath, URL } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { VitePWA } from 'vite-plugin-pwa'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    // PWA: manifest + service worker, so FLOW installs on a phone or PC as a standalone app
    // (own icon, splash screen from background/theme colours, no browser address bar).
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg', 'apple-touch-icon.png'],
      manifest: {
        name: 'FLOW — знания в движении',
        short_name: 'FLOW',
        description: 'Образовательная экосистема колледжа: расписание, задачи, оценки и прогресс.',
        lang: 'ru',
        start_url: '/',
        scope: '/',
        display: 'standalone',
        orientation: 'any',
        background_color: '#f3f2fb',
        theme_color: '#6c63f6',
        icons: [
          { src: 'pwa-192x192.png', sizes: '192x192', type: 'image/png' },
          { src: 'pwa-512x512.png', sizes: '512x512', type: 'image/png' },
          { src: 'maskable-512x512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,woff2}'],
        // iOS splash images are only read by iOS at launch: no need to cache ~1 MB of them.
        globIgnores: ['splash/**'],
        // Client routes fall back to index.html offline, but backend URLs never do:
        // API data must always come from the server (no stale grades from the cache).
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api\//, /^\/v3\/api-docs/, /^\/swagger-ui/],
      },
    }),
  ],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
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
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: false,
  },
})
