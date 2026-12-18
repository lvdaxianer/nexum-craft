# Spec Delta

## MODIFIED Requirements

### Requirement: Managed file changes are asynchronously persisted

系统 SHALL 对 `references`、`artifacts` 和 `git` 中未被平台默认规则或项目 `.gitignore` 排除的文件创建可重试同步任务；`references/raw/` 上传资料 SHALL 与其它 `references` 内容使用相同的 outbox、checkpoint 和恢复范围；`other/`、工作区根目录和排除目录不得创建 outbox 或 checkpoint 内容。同步任务完成前不得阻塞工作副本的正常读写。

#### Scenario: Uploaded material creates a references sync entry

- **WHEN** 用户成功上传文件到 `references/raw/`
- **THEN** 系统创建该文件的可重试同步任务，并在同步状态中反映 pending 或 syncing

#### Scenario: Save enqueues persistence

- **WHEN** 用户或 Agent 修改受管目录中的文件并完成保存
- **THEN** 系统保留最新工作副本并产生待处理同步任务，任务可被后台 worker 领取

#### Scenario: Reconciliation catches an unrecorded change

- **WHEN** 定时对账发现工作副本与最近 checkpoint 不一致且不存在对应待处理任务
- **THEN** 系统补充同步任务，不覆盖或删除工作副本内容

#### Scenario: Uploaded material is recoverable

- **WHEN** 工作区磁盘内容丢失且 `references/raw/` 文件已进入最近 checkpoint
- **THEN** 系统恢复该文件到 `references/raw/`，不把它恢复到工作区根目录或其它 scope

#### Scenario: Excluded content is not synchronized

- **WHEN** 文件位于 `other/`、工作区根目录或平台/项目排除目录
- **THEN** 系统不为该文件创建 references/artifacts/git 的同步或 checkpoint 条目

#### Scenario: Other content is not persisted

- **WHEN** 用户或 Agent 修改 `other/` 或被排除的 Git 路径
- **THEN** 系统不创建对应的同步任务或 checkpoint 内容
