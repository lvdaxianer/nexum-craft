# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime instance uses an explicit selected model

系统 SHALL 在创建可执行 Session 前，将平台选定且已启用的模型配置从 Spring 受控同步到 Nexum Runtime；模型同步 SHALL 包含模型访问地址、模型标识、安全凭据、已保存的总上下文长度和最大输出 token 数；模型不存在、未启用或配置不完整时拒绝创建可执行会话。

#### Scenario: Instantiate runtime with selected model

- **WHEN** 交付服务为有效平台和工作区创建 Nexum Session
- **THEN** Spring 通过服务端模型同步协议写入模型访问地址、模型标识、总上下文长度、最大输出 token 数和安全凭据，后续 Session 使用已保存的模型快照

#### Scenario: Selected model is unavailable

- **WHEN** 平台没有可用的选定模型或模型探测状态不允许使用
- **THEN** 系统返回稳定的模型不可用错误，不创建半初始化 Session
