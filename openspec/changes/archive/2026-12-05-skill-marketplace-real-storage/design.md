# Design

## Context

See `proposal.md` for the motivation and user-visible scope. 当前后端只有模型管理和交付领域，没有 Skill 持久化模型或 Controller；前端 `SkillMarketplacePage.vue` 直接消费 `marketplace.store.ts` 中的 `seedSkills`，引用和发布动作只修改内存数组。仓库外的 Dinghai 工程提供 `dinghai-file-storage-core`、`dinghai-file-storage-local` 和 Spring Boot starter，要求 Java 21 / Spring Boot 3.x，与当前后端运行时一致。

## Goals / Non-Goals

**Goals:**

- 建立平台范围 Skill 资源的数据库事实源和 Dinghai local 文件事实源。
- 让上传、覆盖、审核、启停、发布/下架和删除遵循服务端状态机、权限、并发和审计边界。
- 保持前端页面只通过 API 读取和修改 Skill 状态，并为上传、审核和删除提供可恢复的交互状态。
- 让 dev/test 可以使用确定的本地存储目录和 H2/PostgreSQL migration 验证。

**Non-Goals:**

- 本次不实现项目引用、项目级 Skill 授权或 Agent 运行时 Skill 注入。
- 本次不引入 MinIO、RustFS、OSS 或 OBS；Dinghai provider 切换保留在配置/依赖边界内。
- 本次不建设异步审核队列或通用对象存储后台；文件清理失败必须可追踪，但不扩展为独立任务系统。

## Decisions

### 1. 使用 Skill 领域模块隔离元数据与文件存储

新增 `skill` 包，按现有 `model` 模块拆分 `domain`、`repository`、`service`、`web`。`SkillResource` 保存平台 ID、规范化名称、描述、版本、标签 JSON、对象 Key、原始文件名、MIME、字节数、SHA-256、审核字段、启用/发布字段和 JPA `@Version`。文件内容只通过 Dinghai `FileStorage` 读写，业务代码不直接依赖 `Path` 或 provider SDK。

对象 Key 使用服务端生成的稳定层级：`skills/{platformId}/{skillId}/v{version}/{safeFilename}`；不使用用户原始文件名作为目录，不接受路径分隔符和 `..`。新文件先写入新 Key，数据库提交成功后再清理旧 Key，避免覆盖失败破坏旧资源。

替代方案：把压缩包存进 PostgreSQL 会让事务看似简单，但会放大数据库备份和查询负担；直接写本地路径则绕过 Dinghai 的大小、流式、预签名和 provider 抽象，因此不采用。

### 2. Skill 包采用有界的 ZIP 上传与服务端校验

上传接口使用 `multipart/form-data`，字段包含 Skill 元数据和一个 ZIP 文件。服务端限制文件大小和 MIME，遍历 ZIP 条目时拒绝绝对路径、`..`、重复危险路径和超出条目/解压后大小上限的包，并要求根目录存在 `SKILL.md`。首期保存原始 ZIP，不把每个条目拆成数据库行；内容查看接口通过 Dinghai 流式返回原包或安全的文本预览。

替代方案：允许任意文件会使审核内容不可解释；把 ZIP 完整解压到工作目录会引入路径清理和临时目录回收复杂度，首期不采用。

### 3. 用数据库约束和服务事务实现同名覆盖规则

`normalized_name = trim(name).toLowerCase(Locale.ROOT)`，数据库对 `(platform_id, normalized_name)` 建唯一约束。上传/覆盖服务在同一事务中读取资源并锁定状态：启用资源直接返回名称冲突；未启用资源允许替换，保留资源 ID、版本递增、状态重置为 `PENDING + disabled + OFFLINE`。数据库唯一约束仍是并发兜底，冲突映射为稳定 `409` 错误。

删除仅允许停用且下架的资源。删除先把记录置为逻辑删除/清理中，再执行文件清理；清理失败保留资源和失败信息，不让 UI 误以为删除成功。成功后列表默认排除已删除记录。

### 4. 审核、启用和发布使用分开的命令端点

列表使用 `GET /api/v1/skills`，明确传入分页和 `reviewStatus`/`enabled`/`publicationStatus` 筛选。上传、删除、审核、启用和发布分别使用独立命令端点，避免一个 DTO 可以越权修改审核人、资源 ID 或状态组合。

状态命令由服务端强制校验：只有 `APPROVED` 能启用或发布；停用自动下架；驳回自动停用和下架。每次写入要求当前版本或使用 JPA 乐观锁，避免审核结果覆盖新上传内容。

### 5. 复用现有权限、错误和审计边界

Skill Controller 使用当前 Bearer 会话、平台隔离和统一 `ApiErrorResponse`。新增 Skill 管理/审核权限沿用现有组织权限数据模型；具体权限编码在实现前对照当前 permission seed 和 security matcher，不能由前端信任。审计复用 `AuditLog`/现有审计服务模式，拒绝和成功均记录安全摘要，不记录文件内容、token 或请求体。

### 6. 前端通过真实 API 适配器驱动双 Tab

前端新增 Skill API DTO 映射和分页状态；store 按稳定 ID 增量合并状态变更，不再维护 `seedSkills` 或本地引用项目列表。HTTP transport 增加对 `FormData` 的支持：发送 multipart 时不手动设置 JSON `Content-Type`，仍复用 Bearer、Cookie、401 刷新和统一错误处理。生产/HTTP 模式不回退到 Skill mock；单元测试使用受控 transport/请求断言，不把 mock fixture 作为业务事实源。

页面使用 `待审核` 和 `已审核` 两个 Tab，上传、审核、状态切换和删除都遵循 pending/成功/失败/重试生命周期。删除必须显式确认，成功后才移除列表项；失败保留当前内容和恢复入口。

### 7. Dinghai 依赖与环境配置

后端引入 `io.github.lvdaxianer:dinghai-file-storage-spring-boot-starter:1.0.0`，并在当前应用声明 local provider 的配置：bucket、storage-alias、本地 root、signing key 和 stable-id key。由于当前 Maven 缓存未发现 Dinghai artifact，首次验证前使用仓库外的 Dinghai 源码构建并安装 `1.0.0`；项目代码只保留正常 Maven 坐标，不使用 `systemPath` 或复制 Jar。

dev/test 目录必须隔离，测试使用临时目录和测试密钥；`.env.example` 增加占位配置。生产配置不使用 dev 默认密钥，缺失必需配置时快速失败。

## Risks / Trade-offs

- **文件和数据库不是同一事务** → 使用新对象 Key、版本化元数据、提交后清理旧对象，并对清理失败保留可追踪状态。
- **ZIP 解压可能造成路径穿越或资源耗尽** → 只做流式条目校验，限制单包大小、条目数、单条目解压大小和总解压大小，不把不可信路径直接交给文件系统。
- **同名替换与审核并发** → 使用规范化名称唯一约束、资源行锁/乐观锁和版本条件，任何替换都重置审核状态。
- **Dinghai artifact 在新环境不可解析** → 先验证 1.0.0 发布坐标和本地源码安装路径；若部署环境没有仓库凭据，发布前必须补充内部 Maven 仓库配置，不能提交本地 Jar。
- **现有前端 mock 测试依赖旧 Skill seed** → 将测试改为 API transport 断言和明确的接口响应 fixture，保留其他模块 mock 不扩散到 Skill 生产路径。

## Migration Plan

1. 在任务 worktree 验证 Dinghai 1.0.0 构建/安装，加入最小 Maven 依赖和 local 配置。
2. 添加 Flyway migration；旧前端 seed 不迁移为真实数据，首次启动目录为空时显示空态。
3. 先部署后端 API 和文件根目录，再切换前端 HTTP Skill 页面；旧页面没有真实 Skill 写入，因此无需数据回填。
4. 回滚时关闭前端 Skill HTTP 页面或回退代码版本；已上传文件保留在独立 Skill 根目录，不直接删除，便于人工清理或恢复。
