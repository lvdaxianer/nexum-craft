# Delta for platform/workspace-versioning

## MODIFIED Requirements

### Requirement: Managed workspace scopes have immutable baselines

系统 SHALL 对 `references`、`artifacts` 和 `git` 提供平台版本；每个受管目录首次纳入版本体系时自动创建永久保留的 v1 基线。`other/`、工作区根目录、`.git/` 及平台/项目排除规则命中的路径不得进入版本 manifest、版本数量或 diff 结果。

#### Scenario: First access creates a baseline

- **WHEN** 工作区首次为受管目录启用版本能力
- **THEN** 系统创建 kind 为 baseline、version_no 为 1 的版本，并在列表中标识其不可删除

#### Scenario: Git content is versioned

- **WHEN** 用户读取 Git 工作树版本或生成版本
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
