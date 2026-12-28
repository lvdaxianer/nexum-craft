# platform/workspace-material-upload Specification

## Purpose

为工作区提供可恢复、可重试且受目录边界保护的资料上传能力，使用户能够把需求、设计和接口输入真实保存到 `references/raw/` 并继续使用现有同步与版本管理。

## Requirements

### Requirement: Users can upload multiple workspace materials

系统 SHALL 允许有权访问工作区的用户上传一个或多个任意文件，并将每个成功文件真实写入当前工作区的 `references/raw/` 目录；上传入口不得按文件扩展名或客户端声明的 MIME 类型拒绝合法文件。

#### Scenario: Upload materials successfully

- **WHEN** 用户选择多个合法资料文件并提交上传
- **THEN** 每个文件写入 `references/raw/`，响应返回虚拟路径和文件大小，刷新后文件仍可见

#### Scenario: Upload arbitrary file types

- **WHEN** 用户上传 Markdown、文本、PDF、图片、ZIP 或其它文件类型
- **THEN** 服务端只执行文件名、大小、路径边界和存储安全校验，不因扩展名或 MIME 类型不在预设列表而拒绝文件

#### Scenario: Upload through the workspace surface

- **WHEN** 用户从工作区资料面板选择或拖拽文件
- **THEN** 页面显示每个文件的上传中、成功或失败状态，不要求用户打开终端

### Requirement: Material upload cannot escape references/raw

系统 SHALL 忽略或拒绝客户端提供的任意目标路径，资料上传只能落在目标工作区的 `references/raw/` 下，且不得覆盖 `git/`、`artifacts/`、工作区根目录或其它工作区。

#### Scenario: Reject path escape attempt

- **WHEN** 请求尝试提交 `../git/app`、绝对路径或符号链接目标
- **THEN** 系统返回稳定的路径边界错误且不写入任何文件

### Requirement: Material upload is atomic and retryable

系统 SHALL 使用临时文件完成上传并在成功后原子提交；同名文件 SHALL 不被静默覆盖；单个文件失败 SHALL 不影响同批次其它文件，失败文件 SHALL 可单独重试。

#### Scenario: Retry a failed file

- **WHEN** 多文件上传中一个文件失败而其它文件成功
- **THEN** 页面保留成功结果，仅允许重新提交失败文件，重试成功后更新该文件状态

#### Scenario: Reject duplicate filename safely

- **WHEN** `references/raw/` 已存在同名文件
- **THEN** 系统返回稳定冲突错误或要求用户更换名称，不覆盖原文件

### Requirement: Uploaded materials enter managed persistence

成功上传的资料 SHALL 触发现有 `references` 异步同步和版本恢复链路；上传请求不应在同步完成前伪报为已持久化版本。

#### Scenario: Upload reports sync separately

- **WHEN** 文件已写入工作副本但异步同步仍在排队
- **THEN** 页面显示上传成功但同步状态为进行中，失败时显示可重试同步状态

### Requirement: Raw material listing is bounded and stable

工作区 raw 资料清单 SHALL 以文件名稳定排序并限制单次扫描数量；超过上限时 SHALL 返回稳定的业务错误，不得把无界文件集合全部组装到内存响应中。

#### Scenario: List raw materials within the boundary
- **WHEN** 用户打开工作区资料面板且 raw 目录文件数不超过上限
- **THEN** 返回按文件名稳定排序的资料清单和文件大小

#### Scenario: Raw material directory exceeds the boundary
- **WHEN** raw 目录文件数超过单次清单上限
- **THEN** 返回稳定的超限错误，调用方可提示用户按需清理或使用版本 manifest 查询，服务不返回无界全量结果
