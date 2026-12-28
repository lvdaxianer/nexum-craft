# platform/dashboard-query-boundaries Specification

## Purpose
为 Dashboard 的统计、项目卡片和活动流提供相互独立且有界的读取接口，使每个区域可以独立加载和重试，并让数据库承担分页、排序和聚合工作。

## Requirements

### Requirement: Dashboard sections load independently

Dashboard SHALL 将 stats、项目卡片和 activities 作为独立读取资源；任一资源失败不得阻止其它资源展示，失败区域必须有局部重试入口。

#### Scenario: Project section succeeds while activities fail
- **WHEN** Dashboard 项目接口成功但活动接口失败
- **THEN** 项目区域保持可用，活动区域显示可重试错误，不把整个 Dashboard 标记为失败

#### Scenario: Refresh one section
- **WHEN** 用户刷新 Dashboard 的某个区域
- **THEN** 只重新请求对应资源，不重复加载无关区域

### Requirement: Dashboard project results use database pagination

Dashboard 项目接口 SHALL 在数据库查询阶段执行权限过滤、排序、分页和必要的计数，不得读取所有可见工作区或项目后在内存中切片。

#### Scenario: Large project set
- **WHEN** 可见项目数量大于当前页大小
- **THEN** 数据库只返回当前页所需记录和受控统计数据，响应分页元数据正确且内存不会持有完整项目集合

### Requirement: Dashboard activities use database pagination

Dashboard activities 接口 SHALL 在数据库查询阶段执行平台范围、时间/关键词过滤、稳定排序和分页；响应只包含当前页活动摘要。

#### Scenario: Activity page boundary
- **WHEN** 活动总量超过当前页大小并请求后续页
- **THEN** 返回稳定无重复的当前页和正确 total，服务不先读取全部活动记录

### Requirement: Dashboard stats use bounded aggregates

Dashboard stats SHALL 使用数据库聚合或受控批量统计计算数量；不得为了统计卡片加载所有工作区、活动或详情正文。

#### Scenario: Empty platform
- **WHEN** 当前平台没有可见工作区、项目或活动
- **THEN** stats 返回成功的零值结构，不触发逐资源详情查询
