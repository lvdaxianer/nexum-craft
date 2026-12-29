# Spec Delta

## MODIFIED Requirements

### Requirement: Persistence mismatch diagnostics SHALL be safe and retryable

桥接发现 Runtime 返回不存在的已绑定 Session 时，SHALL 仅对明确的 Session 缺失执行受控恢复；恢复失败时保留原绑定并返回稳定的 Runtime 不可用错误及可执行原因。

#### Scenario: Bound Session is missing from the selected Runtime database

- **WHEN** 平台使用已保存 Session ID 请求 Runtime，Runtime 返回 `NEXUM_SESSION_NOT_FOUND`
- **THEN** 平台使用原工作区上下文、模型、Prompt 和 Skill 配置创建一个替代 Session，并以并发安全的方式更新当前工作区绑定；原绑定只有在替代 Session 创建并绑定成功后才被替换

#### Scenario: Missing Session recovery cannot create or bind a replacement

- **WHEN** Runtime Session 缺失但替代 Session 创建失败、绑定更新失败或请求并发已由另一请求恢复
- **THEN** 平台保留仍有效的原绑定或并发请求已经提交的唯一替代绑定，返回可重试结果，并清理无法成为绑定的替代 Session

#### Scenario: Non-missing Runtime failures are not treated as data drift

- **WHEN** Runtime 未启动、鉴权失败、数据库不可达、模型配置失败或返回非 `NEXUM_SESSION_NOT_FOUND` 的错误
- **THEN** 平台不创建替代 Session，沿用对应的稳定 Runtime/模型错误语义
