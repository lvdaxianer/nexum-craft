## MODIFIED Requirements

### Requirement: Saving metadata uses the existing project update contract

系统 SHALL 使用项目 ID 调用 `PATCH /api/v1/projects/{id}/metadata` 保存名称和描述；请求 SHALL 只承载名称和描述字段，服务端 SHALL 仅校验并修改这两个字段，不得因为来源、类型或模型绑定为空而拒绝合法的资料修改。服务端成功响应后 SHALL 以响应中的项目资料为准更新前端状态。

#### Scenario: Save metadata for a project with incomplete configuration

- **WHEN** 用户提交合法名称和描述，且项目已有的来源、类型或模型绑定为空
- **THEN** metadata 更新成功，名称和描述被保存，已有配置字段保持不变

#### Scenario: Reject invalid metadata at the server boundary

- **WHEN** 请求名称为空、超出长度限制或与同一作用域的其他项目重名
- **THEN** 服务端返回稳定的参数校验或冲突错误，项目原有名称和描述保持不变

#### Scenario: Save valid metadata

- **WHEN** metadata 更新请求成功
- **THEN** 编辑器退出编辑状态，抽屉标题、项目设置内容、项目详情缓存和项目列表中的同一项目均显示服务端返回值

#### Scenario: Prevent repeated save

- **WHEN** 保存请求尚未完成时用户再次点击保存
- **THEN** 保存操作保持忙碌且不发送第二个更新请求

#### Scenario: Failed saves preserve user input and recovery context

- **WHEN** metadata 更新请求返回错误
- **THEN** 编辑器仍保持打开，输入内容不被服务端旧值覆盖，用户修正或重试后可以再次保存
