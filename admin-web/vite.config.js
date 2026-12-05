import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/static': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/uploads': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/doc.html': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/v3': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/webjars': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  }
})
