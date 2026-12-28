# Spec Delta

## ADDED Requirements

### Requirement: Raw material listing is bounded and stable

工作区 raw 资料清单 SHALL 以文件名稳定排序并限制单次扫描数量；超过上限时 SHALL 返回稳定的业务错误，不得把无界文件集合全部组装到内存响应中。

#### Scenario: List raw materials within the boundary
- **WHEN** 用户打开工作区资料面板且 raw 目录文件数不超过上限
- **THEN** 返回按文件名稳定排序的资料清单和文件大小

#### Scenario: Raw material directory exceeds the boundary
- **WHEN** raw 目录文件数超过单次清单上限
- **THEN** 返回稳定的超限错误，调用方可提示用户按需清理或使用版本 manifest 查询，服务不返回无界全量结果
