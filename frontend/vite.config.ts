/// <reference types="vitest/config" />
import path from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const backend = process.env.BACKEND_URL ?? 'http://localhost:8080'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { '@': path.resolve(import.meta.dirname, './src') },
  },
  server: {
    port: 5173,
    // One origin in the browser: no CORS, and session cookies + Google OAuth redirects just work.
    // changeOrigin: false keeps the browser's Host (localhost:5173), so Spring builds
    // the Google redirect_uri against this origin and the whole sign-in stays on one port.
    proxy: {
      '/api': { target: backend, changeOrigin: false },
      '/oauth2': { target: backend, changeOrigin: false },
      // Only the OAuth callback, not /login itself — that is this app's own login page.
      '/login/oauth2': { target: backend, changeOrigin: false },
      '/v3/api-docs': { target: backend, changeOrigin: false },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
  },
})
