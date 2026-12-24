# Proposal

## Why

本次物理机部署暴露出多个容易复现但不易定位的问题：部署目录、端口、磁盘选择、基础软件、初始化数据、管理员凭据和 Runtime 桥接配置缺少统一手册；尤其是 Runtime 与 Backend 使用不同 Token 时，页面只显示“Runtime 暂不可用”，容易误判为 Agent 进程没有启动。需要把已验证的部署步骤、验收证据和故障排查方法沉淀下来，供后续部署和交接复用。

## What Changes

- 新增物理机部署手册，记录 `/opt/nexum-craft` 的目录约定、发布目录和服务拓扑。
- 记录 PostgreSQL、JDK、Docker、Nginx、systemd 等基础环境检查与安装要求。
- 记录组织、角色、权限、管理员账号等初始化数据的来源、触发条件和核验方式。
- 明确 `NEXUM_AUTH_TOKEN` 与 `NEXUM_BRIDGE_TOKEN` 的一致性要求，并给出 401/503 排查路径。
- 增加服务启停、健康检查、登录、新会话创建和测试数据清理的验收清单。
- 增加磁盘、端口、证书、密钥、升级回滚和常见故障的运维注意事项。

## Capabilities

### New Capabilities

本变更只新增运维文档，不改变系统运行行为，因此不新增 OpenSpec capability。

### Modified Capabilities

无。

## Impact

- 新增 `docs/operations/physical-machine-deployment.md`。
- 新增本 OpenSpec 变更记录；不修改应用代码、数据库结构、API 合约或运行时依赖。
- 文档中的命令面向已部署的 Linux 物理机，执行前需要替换主机地址、凭据和证书路径等环境变量。
