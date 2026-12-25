import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发与预览均把 /api 代理到本地 Spring Boot，避免跨域并保持前端调用路径一致。
const proxy = {
  '/api': {
    target: process.env.VITE_BACKEND_URL || 'http://127.0.0.1:8080',
    changeOrigin: true,
    // 浏览器经同源 Vite 代理访问后端，移除 LAN origin 以免被后端跨域规则误拦截。
    configure(proxy) {
      proxy.on('proxyReq', (proxyRequest) => proxyRequest.removeHeader('origin'))
    },
  },
}

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: { host: '0.0.0.0', port: 5173, proxy },
  preview: { host: '0.0.0.0', port: 4173, proxy },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1600,
  },
})
