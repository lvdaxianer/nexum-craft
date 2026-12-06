# Spec Delta

## Purpose

为平台所有业务详情弹框和抽屉定义统一的数据读取时机，使未打开的详情层不产生额外请求，打开后能够按稳定资源 ID 加载、反馈失败并安全重试。

## ADDED Requirements

### Requirement: Business detail overlays load data on open

系统 SHALL 仅在用户打开业务详情 Dialog、Drawer 或嵌套详情层后读取该层专属数据；页面列表请求不得代替或提前触发详情层请求。

#### Scenario: Closed project overlay does not load project resources

- **WHEN** 用户仅进入项目列表页但未打开任一项目弹框
- **THEN** 系统不得为项目弹框发起按项目 ID 的详情或工作区请求

#### Scenario: Opening a project overlay loads scoped data

- **WHEN** 用户点击打开指定项目的项目弹框
- **THEN** 系统按项目 ID 请求项目详情，并按项目 ID 请求该项目的工作区列表

#### Scenario: Opening a workspace overlay loads current data

- **WHEN** 用户点击打开指定工作区详情弹框
- **THEN** 系统按工作区 ID 请求工作区详情，并在详情层挂载后按工作区 ID 请求快照数据

### Requirement: Existing overlay data remains local when no detail read is needed

系统 SHALL 对纯表单、确认操作或列表响应已包含完整展示字段的弹框保持无额外打开读取请求；尚未实现真实后端能力的弹框 SHALL 使用现有 mock 数据或明确空状态。

#### Scenario: Confirm-only overlays do not read on open

- **WHEN** 用户打开删除、停用、撤销或取消等确认弹层但尚未确认
- **THEN** 系统不得发送业务读取请求，只有用户确认后才发送对应变更请求

#### Scenario: Version history keeps open-triggered loading

- **WHEN** 用户打开 Skill 版本历史抽屉
- **THEN** 系统按 Skill ID 请求版本列表；关闭抽屉或未打开抽屉不得触发该请求

#### Scenario: Unimplemented details use mock or empty state

- **WHEN** 弹框展示的业务能力尚未提供真实详情接口
- **THEN** 系统继续使用已有 mock 数据，或展示明确的未上线/空状态，不伪造真实接口成功结果

### Requirement: Overlay loading is recoverable and isolated

系统 SHALL 为打开后触发的详情请求提供局部加载、错误提示和重试，并按稳定资源 ID 隔离状态，避免切换或关闭弹框时旧响应覆盖新资源。

#### Scenario: Overlay request failure can be retried

- **WHEN** 详情请求失败
- **THEN** 弹框保留可关闭的错误状态和重试操作，重试成功后只更新当前资源内容

#### Scenario: Switching overlay targets ignores stale responses

- **WHEN** 用户快速关闭一个资源弹框并打开另一个资源弹框，且前一个请求晚于后一个请求返回
- **THEN** 前一个响应不得覆盖后一个资源的详情、工作区或快照内容
