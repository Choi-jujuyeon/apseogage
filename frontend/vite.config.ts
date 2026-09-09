/// <reference types="vitest/config" />
import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// 운영에서는 Nginx 가 프론트와 API 를 같은 오리진에서 서빙하므로
// API Base URL 을 번들에 박지 않는다. 상대경로 /api/v1 만 사용한다.
// 로컬 개발에서만 dev server 가 /api 를 Edge 로 프록시한다.
export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: process.env.VITE_DEV_API_PROXY_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/app/test-setup.ts'],
    css: false,
  },
})
