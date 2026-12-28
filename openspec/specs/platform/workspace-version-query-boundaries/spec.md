# platform/workspace-version-query-boundaries Specification

## Purpose
为工作区资料搜索、版本 manifest 和文件 diff 定义有界读取行为，避免无界全量扫描、内存分页和逐文件 blob 查询，同时保留按文件查看内容的能力。

## Requirements

### Requirement: Material search is bounded and paged

资料搜索 SHALL 在数据源查询阶段执行工作区范围、关键词和分页；不得默认使用无界查询后在内存中截取结果。

#### Scenario: Search large material set
- **WHEN** 工作区资料数量超过页大小并执行搜索
- **THEN** 返回稳定排序的当前页和分页元数据，服务不持有全量匹配结果

#### Scenario: Search with no matches
- **WHEN** 合法关键词没有匹配资料
- **THEN** 返回成功空页，不触发详情正文或其它工作区读取

### Requirement: Version manifests batch load blob metadata

版本 manifest 列表 SHALL 先分页读取 manifest 条目，再按当前页 blob hash 批量读取元数据；不得在条目循环中逐条调用 blob repository。

#### Scenario: Load manifest page
- **WHEN** 用户打开版本 manifest 的一页
- **THEN** 返回当前页路径、hash、大小和类型等元数据，blob 查询次数与条目数量无关

#### Scenario: Empty manifest page
- **WHEN** 请求的 manifest 页没有条目
- **THEN** 返回空页且不执行 blob 关联查询

### Requirement: Diff results are paged and file content is lazy

diff 接口 SHALL 分页返回文件级变化摘要；文本/二进制正文 SHALL 仅在用户显式请求指定文件 diff 时读取，列表循环不得读取全部文件内容。

#### Scenario: Load diff summary
- **WHEN** 用户请求两个版本或版本与实时工作区的 diff
- **THEN** 返回当前页路径、变化类型和大小变化，不返回未选中文件的正文

#### Scenario: Open one file diff
- **WHEN** 用户选择一个文件查看内容差异
- **THEN** 系统按文件路径和两侧 hash 读取受限正文或二进制摘要，并返回截断/二进制标记
