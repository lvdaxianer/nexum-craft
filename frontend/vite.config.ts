import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { VitePWA } from 'vite-plugin-pwa'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')

  return {
    plugins: [
      vue({ template: { compilerOptions: { isCustomElement: (tag) => tag === 'dinghai-diff-viewer' || tag === 'nexum-chat' } } }),
      VitePWA({
        registerType: 'prompt',
        includeAssets: ['favicon.svg'],
        manifest: {
          name: '云工位 CloudDesk',
          short_name: 'CloudDesk',
          description: '云端一体化 AI 工作平台',
          theme_color: '#6ee7b7',
          background_color: '#0b1120',
          display: 'standalone',
          start_url: '/login',
          icons: [
            { src: '/icon-192.png', sizes: '192x192', type: 'image/png' },
            { src: '/icon-512.png', sizes: '512x512', type: 'image/png' },
            { src: '/icon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
          ],
        },
        workbox: {
          navigateFallback: '/index.html',
          navigateFallbackDenylist: [/^\/api/],
          maximumFileSizeToCacheInBytes: 5 * 1024 * 1024,
        },
        devOptions: { enabled: false },
      }),
    ],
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
