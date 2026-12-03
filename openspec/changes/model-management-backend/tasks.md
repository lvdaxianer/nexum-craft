# Tasks

## 1. 后端模型管理 API

- [x] 1.1 先补充 Model domain、repository、service、controller 的失败测试，覆盖列表筛选、服务端校验、CRUD、默认模型唯一性、默认保护、认证/权限和审计边界。
- [x] 1.2 实现模型实体、Flyway migration、Repository、Service、DTO 和 Controller，接入统一错误响应、平台隔离、权限校验和审计记录。

## 2. 前端真实 API 联调

- [x] 2.1 新增模型 API client 和真实 HTTP/Mock 双模式处理，将 Pinia store 从本地模型状态切换为请求驱动状态。
- [x] 2.2 保留右侧 Drawer + Form 交互，补齐加载、提交失败、重复提交、接口冲突和删除确认反馈，并更新页面/API 测试。

## 3. 验证与交付

- [x] 3.1 增加 `apis/model-management.md`，覆盖 Controller 路由、请求/响应、权限、错误码、分页和 curl 示例。
- [x] 3.2 运行后端 Maven 测试、前端单元测试、类型检查和构建；启动前后端完成浏览器真实接口联调，并核对 migration、审计和错误响应。

## Implementation boundary and dispatch plan

- Module-oriented agent name: Model Management Full-stack Agent。
- Owned responsibility: `backend/src/main/java/com/nexumcraft/platform/model/**`、模型 migration、模型 API 文档，以及 `frontend/src/modules/marketplace/**` 与对应 API/mock 测试。
- Out of scope: 项目级模型授权、真实模型推理调用、Nexum Agent 会话编排、Skill/MCP 后端。
- Integration branch: `develop`。
- Focused verification: 后端模型包测试与前端 marketplace model/API 测试。
- Broader verification: `mvn test`、`npm run test:unit -- --run`、`npm run typecheck`、`npm run build`，再执行浏览器 HTTP 模式联调。
