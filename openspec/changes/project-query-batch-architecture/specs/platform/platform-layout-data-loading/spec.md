# platform/platform-layout-data-loading Specification

## Purpose

定义平台布局和项目入口的请求职责与生命周期，使跨页面常驻监控、项目卡片列表和项目汇总各自独立加载，并在路由切换与重复挂载时保持请求有界。

## ADDED Requirements

### Requirement: Platform layout owns only cross-page data

平台布局 SHALL 只负责认证后的跨页面常驻能力，包括会话监控；项目卡片、项目汇总和项目详情数据 SHALL 由项目页面及其详情层负责。

#### Scenario: Enter projects with an authenticated session

- **WHEN** 已认证用户进入 `/projects`
- **THEN** 项目页面发起项目卡片和项目汇总读取，布局层最多保持一份会话监控生命周期，不代替项目页面请求详情数据

#### Scenario: Navigate between platform pages

- **WHEN** 用户在平台页面之间切换
- **THEN** 常驻会话监控不因项目页面重新挂载而重复创建第二个监控实例，项目列表数据按页面自身生命周期刷新

### Requirement: Independent entry requests have isolated state

项目卡片列表和项目汇总 SHALL 可以独立成功、失败和重试；任一请求的加载状态或错误不得清空、阻塞或覆盖另一请求已成功的数据。

#### Scenario: Summary responds later than cards

- **WHEN** 卡片列表先成功返回而项目汇总仍在加载
- **THEN** 页面立即展示卡片，汇总区域保持局部加载状态，不显示整页阻塞骨架

#### Scenario: Retry only failed entry request

- **WHEN** 项目汇总失败且用户点击重试
- **THEN** 系统只重试汇总接口并保留现有卡片，不重复请求未变化的卡片列表

### Requirement: Route changes ignore stale project responses

项目入口 SHALL 按当前筛选和页码识别请求上下文；旧筛选、旧页码或已离开页面的响应不得覆盖当前卡片、分页或汇总状态。

#### Scenario: Search while a previous page is loading

- **WHEN** 用户在上一页请求返回前修改关键字或归档状态
- **THEN** 旧响应被忽略，当前页面只展示新筛选条件对应的结果和分页信息

#### Scenario: Unmount during project requests

- **WHEN** 用户离开项目页后列表或汇总请求才返回
- **THEN** 响应不得更新已卸载页面的可见状态，也不得触发详情或工作区请求
