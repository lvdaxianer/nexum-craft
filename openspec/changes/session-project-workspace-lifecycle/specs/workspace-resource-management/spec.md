# Spec Delta

## ADDED Requirements

### Requirement: Workspace materials use a fixed upload boundary

系统 SHALL 将用户资料上传固定写入目标工作区的 `references/raw/`，上传入口不得接受任意工作区路径，也不得修改 `git/`、`artifacts/` 或工作区根目录。

#### Scenario: Upload a material into raw references

- **WHEN** 有权用户从工作区资料面板上传需求文档
- **THEN** 文件落在 `references/raw/` 下并进入现有 references 同步与版本管理范围

#### Scenario: Reject terminal upload route

- **WHEN** 客户端尝试调用旧终端上传接口或通过终端选择上传目录
- **THEN** 系统不提供该入口并返回稳定的接口不存在或不支持错误，不写入工作区文件

### Requirement: Workspace deletion removes managed physical resources

系统 SHALL 在删除已确认且可访问的工作区时，清理工作区目录、快照目录、任务和版本相关元数据；清理路径必须位于平台根目录边界内，重复清理不得覆盖其它工作区。

#### Scenario: Delete workspace resources safely

- **WHEN** 归档会话永久删除其工作区
- **THEN** 工作区下的 references、artifacts、git、其它受控目录和快照被清理，路径边界外的文件不受影响
