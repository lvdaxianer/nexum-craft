# Design

## Context

当前前端和独立 Bun Runtime 分别维护自己的 npm manifest 与 lockfile，但都直接依赖 `nexum-ai`。两者版本不一致，且上游 `1.3.5` 的 ChatSurface 顺序修复正是当前平台会话历史/实时消息合并边界所需要的兼容补丁。变更只涉及依赖解析，不改变 Spring Boot bridge 或平台数据模型。

## Goals / Non-Goals

**Goals:**

- 让前端与 Runtime 的 manifest 和 lockfile 都精确解析到 `nexum-ai@1.3.5`。
- 保持现有 import、bridge 协议、Runtime 工厂配置与权限行为不变。
- 使用现有测试和构建命令确认升级后的类型、单元测试与产物构建仍然成立。

**Non-Goals:**

- 不将 `nexum-AI` 上游仓库整体合并到本项目；两个仓库没有共同 Git 历史。
- 不移植上游其他未包含在 `1.3.5` 的功能或内部实现。
- 不修改 Spring Boot API、数据库迁移、部署拓扑或运行时环境变量。

## Decisions

1. **两个消费端统一精确版本。** 直接把两个 `package.json` 的版本声明改为 `1.3.5`，再用各自的 npm lockfile 更新依赖树。这样可避免前端和 Runtime 使用不同的 ChatSurface/协议实现；相比仅升级 Runtime，能够覆盖前端实际渲染消息合并逻辑。

2. **沿用 npm lockfile。** 项目已有两个独立 `package-lock.json`，因此使用 npm 的 lockfile-only 更新保持现有安装方式和可复现解析；不引入 Bun workspace 或重写依赖管理。

3. **以现有集成测试为行为证据。** 本变更不复制上游实现代码；先验证 manifest/lockfile 版本，再运行 Runtime focused tests、前端单元测试、类型检查和生产构建，确保上游补丁与本项目现有适配层兼容。

## Risks / Trade-offs

- [上游补丁可能引入类型或行为不兼容] → 通过两个模块的安装解析、类型检查、单元测试和构建验证；失败时保留可回滚的单一 task commit。
- [两个 lockfile 可能解析出不同的间接依赖树] → 验证 `npm ls nexum-ai` 的直接版本均为 `1.3.5`，并检查 lockfile 中不存在旧的根依赖版本。
- [ChatSurface 顺序修复缺少本项目专属回归覆盖] → 依赖升级任务只负责接收上游修复；使用现有会话/ChatSurface 测试作为集成门禁，不扩大为移植上游测试套件。

## Migration Plan

1. 在 `frontend` 和 `nexum-runtime` 分别更新 manifest 与 lockfile。
2. 运行依赖版本检查、Runtime 测试、前端单元测试、类型检查和生产构建。
3. 若验证失败，回滚本次 task commit；若通过，按 OpenSpec 任务完成、提交并合并回 `develop`。

## Task Boundary / Dispatch

- 模块代理名：Nexum 依赖升级执行者。
- 责任：只更新两个 npm consumer 的 `nexum-ai` 版本与 lockfile，并执行规定的验证命令。
- 允许文件：`frontend/package.json`、`frontend/package-lock.json`、`frontend/src/api/nexum-adapter-extensions.spec.ts`、`nexum-runtime/package.json`、`nexum-runtime/package-lock.json`、`nexum-runtime/test/dependency-version.test.ts`、`nexum-runtime/README.md`、`docs/operations/physical-machine-deployment.md` 以及本 change 目录。
- 范围外：业务源码、Spring Boot API、数据库、部署配置、上游其他功能和无关依赖整理。
- 依赖：上游 npm registry 可访问且 `nexum-ai@1.3.5` 可解析。
- 聚焦验证：两个模块的 `npm ls nexum-ai --depth=0` 均只显示 `1.3.5`。
- broader 验证：`npm test`（Runtime）、`npm run test:unit`、`npm run typecheck`、`npm run build`（frontend）。
- 交接证据：四个 manifest/lockfile 的 diff、命令退出码与测试汇总。
- 执行策略：主 agent 直接执行；该任务只涉及两个共享 lockfile，拆分子 agent 会增加合并冲突而不提供独立模块收益。
