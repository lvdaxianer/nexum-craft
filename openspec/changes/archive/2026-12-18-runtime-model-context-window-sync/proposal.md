# Proposal

## Why

新增模型时平台会保存上下文长度，但没有保存最大输出 token 数；创建快速会话前同步到 Nexum Runtime 的模型请求也遗漏了上下文和输出容量契约。Runtime 因此拒绝模型同步，平台最终只能显示“Runtime 暂不可用”，导致换用户或新会话无法正常工作。

## What Changes

- 在平台向 Nexum Runtime 同步模型时携带已保存的总上下文长度。
- 在模型配置、数据库、API 和表单中补充最大输出 token 数，并把它同步给 Nexum Runtime。
- 为文本模型和多模态模型同步请求补充上下文与输出容量契约测试。
- 为已有模型回填兼容的最大输出 token 数，避免升级后历史配置失效。
- 保持模型目录的用户隔离、平台管理员权限和 Runtime 凭据边界不变。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 模型同步必须同时提供模型访问信息与 Runtime 所需的上下文容量。
- `platform/model-management`: 模型新增和编辑必须维护 Runtime 所需的最大输出 token 数。

## Impact

- 影响后端 `HttpNexumSessionGateway` 的模型同步请求及其测试。
- 新增模型输出容量字段和一条兼容迁移，不改变 Runtime API 路径。
- 修复后，Runtime 能接受现有和新建模型配置，快速会话创建可以继续进入会话初始化流程。
