# Spec Delta

## ADDED Requirements

### Requirement: Chat Surface can read the Runtime model catalog through the bridge
系统 SHALL 允许已授权的工作区、快速会话和交付会话读取 Runtime 提供的模型目录，以便 Chat Surface 展示 LLM 与多模态模型池；模型目录读取不得绕过平台认证、租户隔离或会话归属校验。

#### Scenario: Authorized workspace reads model catalog
- **WHEN** 已登录用户打开仍处于活动状态的工作区会话，Chat Surface 请求 Runtime 模型目录
- **THEN** 工作区 bridge 转发允许的只读模型目录请求，Chat Surface 收到可用于模型选择的模型池

#### Scenario: Authorized quick session reads model catalog
- **WHEN** 已登录用户打开自己拥有的活动快速会话，Chat Surface 请求 Runtime 模型目录
- **THEN** 快速会话 bridge 转发允许的只读模型目录请求，并保持当前会话的 Runtime 访问边界

#### Scenario: Unauthorized model catalog path is rejected
- **WHEN** 请求使用未列入 bridge 白名单的 Runtime 模型路径或不属于当前资源的会话标识
- **THEN** 平台在调用 Runtime 前拒绝请求，不返回模型目录或其他 Runtime 资源内容

### Requirement: Chat Surface can persist a selected Session model pair
系统 SHALL 允许已授权的活动会话通过 Nexum Session 模型接口更新 LLM 和可选多模态模型绑定；更新请求必须只作用于当前会话，并复用现有平台身份和 Runtime 会话归属校验。

#### Scenario: User switches the LLM model
- **WHEN** 用户在模型选择器中选择另一个可用 LLM 模型
- **THEN** bridge 将模型绑定更新发送到当前 Runtime Session，成功后后续运行使用新选择

#### Scenario: User switches the multimodal model
- **WHEN** 用户在模型选择器中选择或清除多模态模型
- **THEN** bridge 只更新当前 Runtime Session 的多模态绑定，并保留 LLM 绑定不变
