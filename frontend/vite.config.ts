import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')

  return {
    plugins: [vue({ template: { compilerOptions: { isCustomElement: (tag) => tag === 'dinghai-diff-viewer' || tag === 'nexum-chat' } } })],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: {
      host: '0.0.0.0',
      port: 11112,
      proxy: {
        '/api': {
          target: env.VITE_DEV_API_ORIGIN || 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
  }
})
