# Tasks

## 1. Runtime PostgreSQL 持久化

- [x] 1.1 将 Runtime 工厂切换为 Nexum beta4 PostgreSQL persistence，并定义数据库 URL、连接池和超时配置；用启动配置测试验证缺少 URL 时快速失败。
- [x] 1.2 为 Runtime 增加 PostgreSQL 连接、migration、Session/消息/事件恢复测试；使用本地测试数据库验证重启后状态和事件序号保持不变。
- [x] 1.3 更新 `nexum-runtime/README.md` 与 Spring Boot Runtime 协议文档，说明 PostgreSQL 配置、表边界、启动就绪和 SQLite 回滚策略；验证文档命令与环境变量一致。

## 2. Nexum bridge URL 修复

- [x] 2.1 新增绝对 URL 解析函数及单元测试，覆盖相对路径、绝对路径、尾斜杠和缺少 origin 的错误场景。
- [x] 2.2 让 Session 与 Delivery Nexum adapter 使用共享 URL 解析结果；运行前端类型检查、单元测试和构建，确认 SSE URL 不再触发 Invalid URL。

## 3. 集成验证

- [x] 3.1 完成 OpenSpec 验证、代码审查和项目卫生检查，并用本地 PostgreSQL 启动 Runtime，通过 health/ready 和真实 bridge 请求验证整体链路。

## Workflow follow-up

- 每个任务通过 RED/GREEN、领域审查和独立任务审计后再标记完成并提交。
- 按任务分支合并回 `develop`，全部任务完成后归档 OpenSpec change 并验证集成分支。
