# PWA 支持设计（可安装 + 应用外壳离线）

日期：2026-12-19
状态：已确认

## 背景

CloudDesk 前端目前只能在浏览器标签页中使用。平台管理员与团队成员希望把控制台像桌面应用一样安装到桌面/程序坞，快速直达。

## 目标

- 浏览器（Chrome / Edge / Safari）可将应用安装到桌面，独立窗口（standalone）运行，带品牌图标。
- 断网时可打开应用外壳（登录页等静态资源），不缓存任何 API 数据。

## 非目标

- 不做 API/会话数据离线缓存（私有部署的内网应用，实时性优先）。
- 不做推送通知（Push Notification）。
- 不改动 `nexum-ai` 运行时包。

## 方案

### 技术选型

使用 `vite-plugin-pwa`（构建期生成 Service Worker，零手写 SW 逻辑）：

- `registerType: 'prompt'`：新版本就绪后提示用户刷新，避免旧缓存滞留。
- `injectRegister: 'auto'`：自动注入注册代码。
- `workbox`：`globPatterns` 预缓存全部构建静态资源；`navigateFallback` 指向 `index.html`；显式 `navigateFallbackDenylist` 排除 `/api`，API 请求永不进 SW 缓存。
- `devOptions.enabled: false`：开发态默认不启用，避免干扰调试。

### Manifest

- `name: 云工位 CloudDesk`，`short_name: CloudDesk`
- `display: standalone`，`start_url: /login`（未登录由路由守卫重定向）
- 主题色/背景色取品牌绿 `#6ee7b7` / 深色 `#0b1120`
- 图标：`icon-192.png`、`icon-512.png`、`icon-maskable-512.png`（maskable 版将 N 字形缩小至安全区，背景满铺）

图标由 `public/favicon.svg`（薄荷绿圆角方块 + 深色 N 字标）用 Playwright 截帧生成 PNG，不引入新依赖。

### index.html 补充

- `<link rel="apple-touch-icon" href="/icon-192.png">`
- `<meta name="theme-color" content="#6ee7b7">`

### 更新提示

注册 SW 的 `onNeedRefresh` 回调里用 ElMessage 风格提示"新版本已就绪，点击刷新"，点击后 `updateSW(true)`。

### 文件变更

| 文件 | 变更 |
|---|---|
| `frontend/package.json` | 新增 `vite-plugin-pwa` |
| `frontend/vite.config.ts` | 注册 VitePWA 插件 |
| `frontend/index.html` | apple-touch-icon、theme-color |
| `frontend/public/icon-*.png` | 新增三档图标 |
| `frontend/src/main.ts` | SW 更新提示逻辑（或单独 composable） |

## 错误处理

- SW 注册失败（HTTP 环境、老浏览器）：静默降级为普通网页，不影响使用。
- 图标生成失败：构建期无依赖，生成脚本一次性执行，产物入库。

## 测试

- `npm run build` 产物包含 `manifest.webmanifest`、`registerSW.js`、预缓存清单。
- 本地 `vite preview` 下 Chrome 出现安装按钮；Lighthouse PWA 检查 installable 通过。
- 全量单测（446 用例）无回归。
