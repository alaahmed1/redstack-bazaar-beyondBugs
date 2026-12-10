import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The backend has no CORS config, so the dev server proxies /api to it.
// Set BAZAAR_API_URL when something else on the machine already owns port 8080.
const apiTarget = globalThis.process.env.BAZAAR_API_URL || 'http://localhost:8080'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true,
      },
    },
  },
})
