# Spec Delta

## ADDED Requirements

### Requirement: Quick session bridge resolves platform and Runtime identifiers

快速会话桥接 SHALL 使用平台会话标识定位当前用户资源，并将内部请求中的会话标识转换为该会话绑定的 Runtime Session ID 后再转发。

#### Scenario: Platform session identifier can send a prompt

- **WHEN** 已创建的活动快速会话通过 `/sessions/{platformSessionId}/nexum/**` 发起 prompt、历史或事件请求
- **THEN** 系统将请求转发到对应 Runtime Session ID，操作成功且不返回交付状态错误

#### Scenario: Permission policy uses the Runtime identifier

- **WHEN** 快速会话读取或修改带有 `sessionID` 的权限策略
- **THEN** 桥接层将该查询标识解析为当前会话的 Runtime Session ID 后再转发

#### Scenario: Identifier outside the current session is rejected

- **WHEN** 桥接请求携带的内部会话标识既不是当前平台会话标识也不是其 Runtime Session ID
- **THEN** 系统拒绝转发并返回稳定的交付状态错误
