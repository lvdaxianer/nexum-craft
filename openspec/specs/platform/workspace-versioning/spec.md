# workspace-versioning Specification

## Purpose

为非 Git 工作区提供可持久化、可比较、可删除和可回退的里程碑版本能力，使受管目录的内容变化具备清晰且受权限保护的历史边界。

## Requirements

### Requirement: Managed workspace scopes have immutable baselines

系统 SHALL 对 `references`、`artifacts` 和 `git` 提供平台版本；每个受管目录首次纳入版本体系时自动创建永久保留的 v1 基线。`other/`、工作区根目录、`.git/` 及平台/项目排除规则命中的路径不得进入版本 manifest、版本数量或 diff 结果。

#### Scenario: First access creates a baseline
- **WHEN** 工作区首次为受管目录启用版本能力
- **THEN** 系统创建 kind 为 baseline、version_no 为 1 的版本，并在列表中标识其不可删除

#### Scenario: Git content is versioned
- **WHEN** 用户读取工作区版本或生成版本
- **THEN** `git/` 中未被排除的代码文件出现在对应 scope 的 manifest 和 diff 中

#### Scenario: Git content is excluded
- **WHEN** 用户读取工作区版本或生成版本
- **THEN** 被平台排除规则命中的 Git 内容不会出现在版本 manifest、版本数量或 diff 结果中

#### Scenario: Git metadata is excluded
- **WHEN** 用户读取工作区版本或生成版本
- **THEN** `git/.git` 和平台默认排除目录不会出现在版本 manifest、版本数量或 diff 结果中

#### Scenario: Other content is excluded
- **WHEN** 用户在 `other/` 或排除目录中创建或修改文件
- **THEN** 文件不会触发平台版本、不会出现在 manifest 或 diff 中

### Requirement: Users can create and list milestone versions

系统 SHALL 允许用户为当前工作副本生成带可选说明的 manual 版本，并按版本号倒序查询版本元数据和分页 manifest 条目。

#### Scenario: Create a manual version
- **WHEN** 用户为发生变化的受管目录提交版本说明并确认生成
- **THEN** 系统创建下一个连续 version_no，记录创建人、时间、说明、文件数和总大小

#### Scenario: Reject an unchanged workspace
- **WHEN** 当前工作副本与最近版本内容完全一致
- **THEN** 系统返回 `NO_CHANGES`，不创建新的 manual 版本

### Requirement: Version count limits are enforceable

系统 SHALL 按平台配置限制 baseline 与 manual 版本总数，默认上限为 5；达到上限时不得静默覆盖版本，必须返回可供客户端选择淘汰对象的业务错误或执行显式启用的自动轮转策略。

#### Scenario: Manual limit requires a choice
- **WHEN** manual 版本生成会超过当前上限且淘汰策略为手动
- **THEN** 系统返回 `VERSION_LIMIT_REACHED` 及可淘汰的 manual 版本列表，不创建新版本

#### Scenario: Baseline cannot be evicted
- **WHEN** 用户选择淘汰版本
- **THEN** baseline 不在可淘汰列表中，系统拒绝删除 baseline 并返回 `BASELINE_IMMUTABLE`

### Requirement: Manual versions can be deleted safely

系统 SHALL 允许删除任意 manual 版本，并将删除识别为破坏性操作；删除请求不得删除 baseline，也不得泄露其它平台版本信息。

#### Scenario: Delete a manual version
- **WHEN** 用户确认删除属于当前工作区和平台的 manual 版本
- **THEN** 版本不再出现在列表或 diff 选择器中，其内容引用进入异步回收流程

#### Scenario: Reject a baseline deletion
- **WHEN** 用户请求删除 baseline
- **THEN** 系统返回 400 与 `BASELINE_IMMUTABLE`，版本和工作副本均不改变

### Requirement: Versions and live workspaces are comparable

系统 SHALL 支持任意两个版本之间以及版本与当前工作副本之间的文件级 diff；结果必须分页，并为每个文件返回新增、修改或删除类型及大小变化。

#### Scenario: Compare two versions
- **WHEN** 用户选择同一受管目录的两个版本
- **THEN** 系统返回分页变更清单，路径相同但内容 hash 不同的文件标记为修改，单侧存在的文件标记为新增或删除

#### Scenario: Compare a version with live content
- **WHEN** 用户选择当前工作副本作为一侧
- **THEN** 系统基于实时工作副本生成临时 manifest 并返回与目标版本的差异，不创建新的版本记录

### Requirement: Text and binary differences have distinct representations

系统 SHALL 对可识别且不超过大小限制的文本文件提供行级新增/删除统计和内容对比；二进制文件或超大文本文件只返回已变更及大小变化，不返回内容 diff。

#### Scenario: Show text file diff
- **WHEN** 用户请求两个版本中同一路径的普通文本文件内容
- **THEN** 系统返回两侧内容及截断标记，调用方可以渲染行级删除和新增

#### Scenario: Avoid binary content diff
- **WHEN** 用户请求二进制文件或超过行级 diff 大小限制的文件
- **THEN** 系统返回 `binary=true` 或 `truncated=true` 及大小变化，不返回可渲染的文本内容

### Requirement: Restoring a version is explicit and atomic

系统 SHALL 支持将版本内容恢复到当前工作副本；当存在未生成版本的变化时，恢复确认必须展示覆盖范围，并允许先为当前状态生成 manual 版本，恢复失败不得留下半恢复目录。

#### Scenario: Restore with a safety snapshot
- **WHEN** 用户确认恢复且选择先保存当前状态
- **THEN** 系统先生成当前状态 manual 版本，再将目标版本完整写入工作副本并返回恢复后的状态

#### Scenario: Failed restore preserves the live workspace
- **WHEN** 恢复过程中任一文件无法准备
- **THEN** 系统报告恢复失败、保留原工作副本不变，并允许用户重试

### Requirement: Version APIs enforce workspace and platform scope

系统 SHALL 对版本、manifest、diff、删除和恢复请求同时校验当前平台、工作区和受管目录边界；跨平台或越权资源必须以安全的未找到或无权限结果响应。

#### Scenario: Cross-platform version access is rejected
- **WHEN** 用户使用其它平台工作区或版本 ID 请求详情、diff、删除或恢复
- **THEN** 系统返回安全 404 或授权错误，不返回版本、路径或物理目录信息
