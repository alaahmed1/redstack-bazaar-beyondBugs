import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The backend has no CORS config, so the dev server proxies /api to it.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
