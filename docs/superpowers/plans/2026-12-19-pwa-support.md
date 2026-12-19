# PWA 支持实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 CloudDesk 前端可安装为桌面应用（manifest + 图标 + 应用外壳离线），不缓存 API 数据。

**Architecture:** 用 `vite-plugin-pwa` 构建期生成 Service Worker 与 manifest；预缓存全部构建静态资源，`/api` 走网络；注册完成后监听 `onNeedRefresh` 用 Element Plus Message 提示刷新。图标从现有 `public/favicon.svg` 用项目自带的 Playwright 一次性截帧生成三档 PNG 并入库。

**Tech Stack:** Vite 7、`vite-plugin-pwa`（workbox generateSW）、Playwright（仅用于一次性图标生成脚本）。

**Spec:** `docs/superpowers/specs/2026-12-19-pwa-support-design.md`

---

### Task 1: 生成 PWA 图标

**Files:**
- Create: `frontend/public/icon-192.png`、`frontend/public/icon-512.png`、`frontend/public/icon-maskable-512.png`
- Create（临时）: `/tmp/gen-pwa-icons.mjs`

- [ ] **Step 1: 写一次性图标生成脚本**

```bash
cat > /tmp/gen-pwa-icons.mjs <<'EOF'
import { chromium } from 'playwright'

const svg = await import('node:fs').then(fs => fs.readFileSync('public/favicon.svg', 'utf8'))
const browser = await chromium.launch()

async function shot(size, padded) {
  const page = await browser.newPage({ viewport: { width: size, height: size } })
  const scale = padded ? 0.72 : 1 // maskable 安全区
  await page.setContent(`<!doctype html><html><body style="margin:0;background:#6ee7b7;display:grid;place-items:center;width:${size}px;height:${size}px">
    <div style="width:${Math.round(size * scale)}px;height:${Math.round(size * scale)}px">${svg}</div>
  </body></html>`)
  await page.screenshot({ path: `public/icon-${padded ? 'maskable-' : ''}${size}.png` })
  await page.close()
}

await shot(192, false)
await shot(512, false)
await shot(512, true)
await browser.close()
EOF
cd frontend && node /tmp/gen-pwa-icons.mjs
```

- [ ] **Step 2: 验证产物**

```bash
file public/icon-192.png public/icon-512.png public/icon-maskable-512.png
# 期望：三个 PNG，尺寸 192x192 / 512x512 / 512x512
```

---

### Task 2: 接入 vite-plugin-pwa 与 index.html

**Files:**
- Modify: `frontend/package.json`
- Modify: `frontend/vite.config.ts`
- Modify: `frontend/index.html`

- [ ] **Step 1: 安装依赖**

```bash
cd frontend && npm install -D vite-plugin-pwa
```

- [ ] **Step 2: vite.config.ts 注册插件**

在文件顶部 import 区追加：

```ts
import { VitePWA } from 'vite-plugin-pwa'
```

在 `plugins: [vue(...)]` 数组中，vue(...) 之后追加：

```ts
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
```

- [ ] **Step 3: index.html 补充安装相关标签**

在 `<link rel="icon" href="/favicon.svg" />` 之后追加：

```html
    <link rel="apple-touch-icon" href="/icon-192.png" />
```

把 `<meta name="theme-color" content="#f5f7f5" />` 改为：

```html
    <meta name="theme-color" content="#6ee7b7" />
```

---

### Task 3: SW 注册与更新提示

**Files:**
- Create: `frontend/src/composables/useServiceWorker.ts`
- Modify: `frontend/src/main.ts`

- [ ] **Step 1: 写更新提示 composable**

```ts
import { ElMessage } from 'element-plus'
import { useRegisterSW } from 'virtual:pwa-register/vue'

export function useServiceWorker(): void {
  if (!import.meta.env.PROD) return
  const { needRefresh, updateServiceWorker } = useRegisterSW()
  import('vue').then(({ watch }) => {
    watch(needRefresh, (value) => {
      if (!value) return
      ElMessage({
        message: '新版本已就绪，点击刷新立即生效',
        type: 'success',
        duration: 0,
        showClose: true,
        onClose: () => updateServiceWorker(true),
      })
    })
  })
}
```

- [ ] **Step 2: main.ts 挂载**

`frontend/src/main.ts` 顶部 import 区追加：

```ts
import { useServiceWorker } from '@/composables/useServiceWorker'
```

`createApp(App)` 之前追加：

```ts
useServiceWorker()
```

- [ ] **Step 3: 声明 virtual 模块类型**

确认 `frontend/src/env.d.ts` 存在并包含（不存在则追加）：

```ts
/// <reference types="vite-plugin-pwa/client" />
```

---

### Task 4: 验证与提交

**Files:**
- 无新增（验证任务）

- [ ] **Step 1: 生产构建**

```bash
cd frontend && npm run build
# 期望：构建成功，dist/ 下出现 manifest.webmanifest、registerSW.js、sw.js
ls dist/manifest.webmanifest dist/sw.js dist/registerSW.js dist/icon-512.png
```

- [ ] **Step 2: 安装能力冒烟（vite preview + Playwright）**

```bash
cd frontend && npx vite preview --port 4173 &
node -e "
const { chromium } = require('playwright');
(async () => {
  const browser = await chromium.launch()
  const page = await browser.newPage()
  await page.goto('http://localhost:4173/login', { waitUntil: 'networkidle' })
  const manifest = await page.evaluate(() => fetch('/manifest.webmanifest').then(r => r.json()))
  console.log('manifest:', manifest.name, manifest.display, manifest.icons.length, 'icons')
  const swState = await page.evaluate(() => navigator.serviceWorker?.getRegistration().then(r => r?.active?.state ?? 'none'))
  console.log('sw:', swState)
  await browser.close()
})()"
# 期望：manifest: 云工位 CloudDesk standalone 3 icons；sw: activated
```

- [ ] **Step 3: 全量单测无回归**

```bash
cd frontend && npx vitest run
# 期望：98 个测试文件 446 个用例全部通过
```

- [ ] **Step 4: 提交**

```bash
cd /Users/lvdaxianer/workspace/my/project/nexum-craft
git add frontend/package.json frontend/package-lock.json frontend/vite.config.ts \
  frontend/index.html frontend/src/env.d.ts frontend/src/main.ts \
  frontend/src/composables/useServiceWorker.ts \
  frontend/public/icon-192.png frontend/public/icon-512.png frontend/public/icon-maskable-512.png
git commit -m "$(cat <<'EOF'
✨ feat(pwa): 前端支持安装为桌面应用

引入 vite-plugin-pwa，构建期生成 manifest 与 Service Worker，
预缓存应用外壳静态资源，/api 请求始终走网络不缓存。
新增 192/512/maskable 三档品牌图标，SW 新版本就绪后提示刷新。

Refs: docs/superpowers/specs/2026-12-19-pwa-support-design.md
EOF
)"
```

---

## Self-Review 记录

- Spec 覆盖：manifest（Task 2）、图标（Task 1）、SW 预缓存 + /api 排除（Task 2）、apple-touch-icon/theme-color（Task 2）、更新提示（Task 3）、验证（Task 4）。无缺口。
- 无占位符；各任务代码完整可复制。
- 类型一致：`useServiceWorker()`、`updateServiceWorker(true)`、`navigateFallbackDenylist` 均为 vite-plugin-pwa 现行 API。
