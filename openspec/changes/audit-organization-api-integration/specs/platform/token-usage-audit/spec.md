# Spec Delta

## MODIFIED Requirements

### Requirement: 系统必须记录带业务归属的 Token 使用事件

系统 MUST 接收 Nexum 单次 Run 的 usage 事件，并保存当前用户、平台、项目、工作区、Session、Run、事件时间、模型调用次数、prompt Token、completion Token 和可计算的总 Token。缺失的供应商 Token 字段 MUST 保留为不可用状态，不得伪造精确值；本地开发链路 MUST 能通过配置将 Runtime Hook 指向该接收端点。

#### Scenario: 成功接收并保存 usage 事件

- **WHEN** 已认证的 Runtime Hook 提交包含项目和用户上下文的 `run.usage` 事件
- **THEN** 系统保存一条可查询的 Token 使用明细，并将总 Token 计算为 prompt Token 与 completion Token 之和

#### Scenario: 重复投递同一事件

- **WHEN** Runtime 因重试再次提交相同的事件 ID 和 Run ID
- **THEN** 系统保持一条明细，不重复增加任何统计值

#### Scenario: 事件缺少供应商 Token

- **WHEN** usage 事件只有模型调用次数或上下文 Token，没有 prompt/completion Token
- **THEN** 系统保存可用字段，并将总 Token 标记为不可精确统计而不是写入估算值

#### Scenario: Runtime 使用配置完成真实上报

- **WHEN** Nexum Runtime 启用了 Token Usage Plugin，并配置了接收 URL、共享密钥和有界超时
- **THEN** 每次 `run.usage` 事件都发送到平台内部接收接口，平台保存成功、拒绝或重试所需的可诊断结果

### Requirement: 系统必须按时间和业务维度聚合 Token 使用量

系统 MUST 支持按 Asia/Shanghai 的日、月、年边界聚合 Token 使用明细，并支持当前用户、项目和工作区筛选。聚合结果 MUST 返回输入 Token、输出 Token、总 Token、模型调用次数及明细覆盖范围；真实查询不得以固定前端种子数据替代数据库结果。

#### Scenario: 按日查询项目排行

- **WHEN** 调用方选择一个北京时间日期并请求项目排行
- **THEN** 系统返回该日期内按总 Token 降序排列的项目结果，并包含输入、输出和总 Token

#### Scenario: 按月或年查询

- **WHEN** 调用方选择月份或年份
- **THEN** 系统按对应北京时间自然月或自然年聚合，不把相邻时间段的事件混入结果

#### Scenario: 筛选当前用户或项目

- **WHEN** 调用方提供用户 ID、项目 ID 或工作区 ID 筛选条件
- **THEN** 系统只返回调用方有权访问且匹配全部筛选条件的统计结果

#### Scenario: 查询范围没有数据

- **WHEN** 合法查询范围内不存在 Token 使用事件
- **THEN** 系统返回成功响应和空结果，不返回 404 或服务端错误，页面显示明确空状态

### Requirement: Token 统计查询必须受平台认证和租户边界保护

系统 MUST 要求 Token 统计查询使用平台现有认证机制，并始终使用认证主体的平台 ID 进行数据隔离。内部 Hook 接收边界 MUST 只接受受控 Runtime 身份，不能通过浏览器公开调用。

#### Scenario: 未认证访问统计

- **WHEN** 请求没有有效平台会话
- **THEN** 系统拒绝请求并返回现有统一未认证错误格式

#### Scenario: 跨平台查询

- **WHEN** 请求参数尝试读取其他平台的项目或用户统计
- **THEN** 系统返回空的授权范围结果或统一无权限错误，并且不泄露其他平台数据

### Requirement: 审计记录下必须提供 Token 排行榜页面

前端 MUST 在「审计记录」下提供「Token 排行榜」子页面，支持日、月、年切换，展示当前用户总消耗、项目排行以及输入/输出/总 Token。页面 MUST 对首次加载、刷新、空结果、请求失败和窄屏布局提供可理解的状态反馈，并在开发真实 HTTP 模式下使用服务端结果。

#### Scenario: 打开排行榜页面

- **WHEN** 已认证用户进入「审计记录 → Token 排行榜」
- **THEN** 页面默认展示当前统计周期的用户总消耗和项目排行榜，并显示当前时间粒度

#### Scenario: 切换统计粒度或筛选条件

- **WHEN** 用户切换日/月/年或项目筛选
- **THEN** 页面请求对应查询并更新结果，保留当前页面结构，不展示过期查询结果

#### Scenario: 加载失败或无数据

- **WHEN** 查询失败或结果为空
- **THEN** 页面分别显示可重试的错误状态或明确的空状态，不显示误导性的零值排行
