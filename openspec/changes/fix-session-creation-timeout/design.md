# Design

## Decision

在 Runtime 的交付自动插件常量中加入 `token-usage`，并让会话创建使用该常量作为 `automaticLoopPluginIDs`。这样平台-owned 插件无需等待浏览器权限响应，仍保留其他插件的默认授权流程。

## Deployment Requirements

Runtime 发布物必须包含 `plugins/token-usage/plugin.json` 和 `plugins/token-usage/index.ts`，并在 Runtime 实际加载的 `EnvironmentFile` 中设置 Usage Sink URL/Token。修改 Runtime 后按 Runtime、Backend、Nginx 顺序恢复服务，因为 systemd 依赖会联动停止下游服务。

## Failure Behavior

如果自动插件缺失或激活仍返回错误，Backend 日志必须能定位到 Runtime 插件激活失败；部署验收应以插件激活 `200` 和会话创建 `201` 为准，而不是只看 systemd `active`。
