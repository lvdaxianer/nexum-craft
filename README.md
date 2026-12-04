# Nexum Craft

Nexum Craft 是基于 Vue、Spring Boot 和 nexum-ai 的私有化 AI Coding 平台。

## 当前阶段

第一阶段先完成前端原型，页面通过 Mock API 跑通；后续按业务模块逐步接入 Spring Boot 和 Nexum Bridge 接口。

## 技术方向

- 前端：Vue 3、TypeScript、Vite、Pinia、SCSS
- 业务后端：Spring Boot
- Agent Runtime：Bun + nexum-ai
- 存储：Spring/PostgreSQL 保存业务事实，Nexum/Bun 使用 SQLite 保存会话中间产物，部署 POC 产物写入 `.delivery-runs/{roundId}`

## 交付 POC

最小闭环已经按“需求材料 → PRD → OpenSpec → 开发 → 测试 → 部署/验收”建模。Spring Boot 提供交付 REST API 和 round-scoped Nexum bridge；独立 `nexum-runtime` 提供 Nexum Chat Protocol。启动顺序、模型注入、SQLite 路径和 API 字段见 [apis/delivery.md](apis/delivery.md) 与 [nexum-runtime/README.md](nexum-runtime/README.md)。浏览器不直接持有 Nexum Runtime token。

前端本机默认使用 HTTP API 模式；如只做页面开发，可设置 `VITE_DELIVERY_MODE=mock` 回退到现有演示适配器。

本机验收可直接运行 `./scripts/delivery-poc-smoke.sh`。脚本会启动带模型配置的 Nexum Runtime，验证认证、Capabilities、Session 与 SQLite 恢复，再执行 Spring/H2 交付闭环和前端生产构建。
