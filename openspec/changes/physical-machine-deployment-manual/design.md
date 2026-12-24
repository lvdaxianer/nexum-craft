# Design

## 文档结构

手册按“部署前检查 → 安装与目录 → 配置 → 初始化 → 启动 → 验收 → 故障排查 → 运维安全”组织，先给出可执行命令，再说明每条检查解决的风险。

## 关键约束

- 生产服务使用 `/opt/nexum-craft`，发布物放在带时间戳的 `releases/` 目录，`current` 指向当前版本。
- Runtime 只监听本机地址，Backend 通过桥接 Token 访问 Runtime，浏览器不能直接绕过 Backend 访问 Runtime。
- `NEXUM_AUTH_TOKEN` 和 `NEXUM_BRIDGE_TOKEN` 必须为同一个值；Token 不写入仓库、日志或文档示例中的真实值。
- 初始化数据以仓库中的 `backend/src/main/resources/organization/bootstrap.json` 和生产管理员配置为准，初始化后必须查询数据库验证。
- 验收要覆盖“进程存活”和“真实业务链路”：至少包括健康检查、登录和创建/清理一个测试会话。

## 证据来源

手册内容基于本次 `10.100.30.251` 物理机部署的实际目录、systemd 服务、端口、数据库初始化和端到端 smoke test 结果整理；示例命令使用占位符，避免携带生产密钥。
