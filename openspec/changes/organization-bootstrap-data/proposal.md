# Proposal

## Why

新部署的组织表为空时，平台没有可直接登录的管理员、开发者和组织归属，必须手工补齐数据才能进入组织管理。需要把这组默认数据变成可编辑的 JSON 资源，并在空表启动时幂等导入，保证管理员和开发者都能直接登录且属于 `lvdaxianer` 根部门。

## What Changes

- 新增可编辑的组织初始化 JSON，定义 `lvdaxianer` 根部门、`platform-admin` 与 `development` 两个角色，以及管理员和开发者用户。
- 应用启动时按当前平台的组织表空状态导入 JSON；非空数据不被默认数据覆盖。
- 管理员角色继续拥有全部已注册菜单权限和用户管理权限，开发者角色拥有工作台、项目、会话三个菜单权限。
- 管理员与开发者账号使用配置中的用户名和密码，密码只从配置/环境变量读取，不写入 JSON。
- 开发环境提供可通过环境变量覆盖的开发者默认登录配置，并同步前端 mock 数据到这两个角色和一个根部门。

## Capabilities

### New Capabilities

- `organization/bootstrap-data`: 定义组织空表启动时从可编辑 JSON 资源初始化部门、角色、权限和内置用户的行为。

### Modified Capabilities

<!-- 本次不改变既有组织权限管理接口的业务契约。 -->

## Impact

- 后端认证配置、启动初始化服务、组织/权限仓储和用户领域模型。
- `backend/src/main/resources/organization/bootstrap.json` 及各环境认证配置。
- 前端组织 mock fixtures；不新增外部 API 路由或数据库迁移。
