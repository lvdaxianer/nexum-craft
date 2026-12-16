# Nexum Craft Web

前端所有浏览器运行时都通过 `/api/v1` 访问 Spring Boot 真实 API；开发时可用根目录 `.env.example` 配置
`VITE_API_MODE=http` 与 `VITE_DEV_API_ORIGIN`。`Mock` transport 仅供显式测试模式使用，正常浏览器运行时即使传入
`VITE_API_MODE=mock` 也不会回退到本地数据。仓库中的 Mock Playwright 套件通过显式 `--mode test` 隔离，不能代表正常开发或生产运行时。Skill 广场不提供内存 seed：页面只展示后端返回的“已审核”与“待审核”资源。

Skill ZIP 上传后先进入待审核；审核通过后才能启用或发布。前端会携带后端返回的 `lockVersion` 执行状态变更和删除，
遇到同名冲突或权限错误会保留上传弹层，允许用户修正后重试。

上传入口只需要选择一个 ZIP 文件，不再填写 Skill 名称、描述或标签。扁平 ZIP 使用文件名（去掉 `.zip`）作为名称，
唯一顶层目录 ZIP 使用目录名作为名称；描述由后端从 `SKILL.md` 的 `description` frontmatter 提取。

本地验证：

```bash
npm ci
npm run typecheck
npm run test:unit
npm run build
```
