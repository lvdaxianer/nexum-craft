# Design

## Context

当前启动流程只按配置预置平台管理员角色和用户，管理员没有部门归属，也没有开发者账号。组织实体按平台 ID 隔离，部门、角色和用户表都支持逻辑删除；因此初始化必须只针对当前平台的活跃数据执行，并且不能覆盖已有组织配置。

## Goals / Non-Goals

### Goals

- 用 classpath JSON 作为默认组织数据的唯一可编辑名称、角色和权限来源。
- 仅在对应组织数据为空时导入，重复启动不产生重复部门、角色、权限或用户。
- 将两个内置用户都放到 `lvdaxianer` 根部门，并保证新用户状态为启用。
- 保持生产环境无默认密码：没有完整配置时跳过需要凭据的内置用户初始化。

### Non-Goals

- 不通过 JSON 保存明文密码。
- 不删除或重命名已有数据库数据。
- 不新增组织管理 HTTP 接口或改变现有权限判断逻辑。

## Decisions

### Decision: JSON 只保存组织描述，凭据由配置提供

- **Choice**：JSON 用户记录使用 `credentialKey` 引用 `admin` 或 `developer` 配置；用户名、密码和是否同步密码由 `AuthProperties` 提供。
- **Rationale**：名称、角色和部门可以由文件修改，同时避免把密码提交到仓库；开发环境仍可通过默认配置直接登录，生产环境必须注入凭据。
- **Alternatives considered**：把密码放入 JSON 会造成密钥泄漏；完全依赖数据库脚本又无法满足文件可编辑和空表启动要求。

### Decision: 空表判定按实体表分别处理

- **Choice**：当前平台的活跃部门为空时导入部门；活跃角色为空时导入角色和权限；活跃用户为空时导入用户。每个导入阶段都使用 JSON key/code 和用户名做幂等保护。
- **Rationale**：允许从已有部分数据的旧部署恢复缺失的组织表，同时不覆盖任何已有业务数据。
- **Alternatives considered**：要求三张表同时为空会让部分初始化失败的部署无法自动补齐；每次启动强制同步则会覆盖管理员在 UI 中的配置。

### Decision: 管理员权限使用 `*` 展开，开发者使用叶子菜单编码

- **Choice**：JSON 中 `platform-admin` 的权限列表使用 `*`，运行时展开为当前 `MenuPermissionCatalog` 全部叶子菜单及 `platform:user:manage`；`development` 固定配置工作台、项目、会话三个菜单权限。
- **Rationale**：管理员自动继承未来新增的菜单权限；开发者严格遵循菜单权限控制，不能仅凭接口调用获得权限。
- **Alternatives considered**：把管理员权限逐项硬编码在 JSON 会随菜单目录演进而过期；给开发者操作权限会超出截图确认的三项菜单范围。

## Risks / Trade-offs

- JSON 格式或权限编码错误会阻止启动，服务应快速失败并给出不包含密码的配置错误。
- 开发环境默认密码只适用于本地开发，生产 profile 不提供默认值；部署文档和 `.env.example` 明确使用环境变量覆盖。
- 现有非空组织数据不会自动获得开发者账号，需要管理员通过组织管理页面维护，这是避免覆盖既有配置的有意取舍。

## Migration / Rollout

无需数据库迁移。部署新版本后，空组织表在启动阶段读取 classpath JSON；已有非空组织表保持原状。开发环境可使用 `NEXUM_AUTH_DEVELOPER_USERNAME` 和 `NEXUM_AUTH_DEVELOPER_PASSWORD` 覆盖默认开发者凭据。

## Open Questions

无。
