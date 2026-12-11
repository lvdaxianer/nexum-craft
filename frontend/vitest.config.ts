import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue({ template: { compilerOptions: { isCustomElement: (tag) => tag === 'dinghai-diff-viewer' || tag === 'nexum-chat' } } })],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
      // chat-surface 基于 SolidJS，测试环境需解析到浏览器构建而非 SSR 构建
      'solid-js/web': 'solid-js/web/dist/web.js',
      'solid-js/store': 'solid-js/store/dist/store.js',
    },
  },
  test: {
    environment: 'happy-dom',
    globals: true,
    setupFiles: ['./tests/setup.ts'],
    exclude: ['node_modules/**', 'dist/**', 'tests/e2e/**'],
    server: {
      deps: {
        // nexum-ai 的 chat-surface 基于 SolidJS，需走 Vite 解析以应用浏览器构建别名
        // Element Plus 与其 CJS 依赖 async-validator 需一并内联，避免表单校验构造器在 Node ESM 下解析失败
        inline: [/nexum-ai/, /solid-js/, /element-plus/, /async-validator/],
      },
    },
  },
})
