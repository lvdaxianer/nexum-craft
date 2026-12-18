# Proposal

## Why

新增模型时平台会保存上下文长度，但创建快速会话前同步到 Nexum Runtime 的模型请求遗漏了这个必填容量字段。Runtime 因此拒绝模型同步，平台最终只能显示“Runtime 暂不可用”，导致换用户或新会话无法正常工作。

## What Changes

- 在平台向 Nexum Runtime 同步模型时携带已保存的总上下文长度。
- 为文本模型和多模态模型同步请求补充上下文容量契约测试。
- 保持模型目录的用户隔离、平台管理员权限和 Runtime 凭据边界不变。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 模型同步必须同时提供模型访问信息与 Runtime 所需的上下文容量。

## Impact

- 影响后端 `HttpNexumSessionGateway` 的模型同步请求及其测试。
- 不新增数据库字段，不改变模型新增/编辑接口，不改变 Runtime API 路径。
- 修复后，Runtime 能接受现有模型配置，快速会话创建可以继续进入会话初始化流程。
