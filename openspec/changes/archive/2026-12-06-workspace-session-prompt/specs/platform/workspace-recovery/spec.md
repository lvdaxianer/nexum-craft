# Delta for platform/workspace-recovery

## MODIFIED Requirements

### Requirement: Managed file changes are asynchronously persisted

系统 SHALL 对 `references`、`artifacts` 和 `git` 中未被平台默认规则或项目 `.gitignore` 排除的文件创建可重试同步任务；`other/`、工作区根目录和排除目录不得创建 outbox 或 checkpoint 内容。

#### Scenario: Save enqueues persistence

- **WHEN** 用户或 Agent 修改受管目录中的文件并完成保存
- **THEN** 系统保留最新工作副本并产生待处理同步任务，任务可被后台 worker 领取

#### Scenario: Reconciliation catches an unrecorded change

- **WHEN** 定时对账发现工作副本与最近 checkpoint 不一致且不存在对应待处理任务
- **THEN** 系统补充同步任务，不覆盖或删除工作副本内容

#### Scenario: Other content is not persisted

- **WHEN** 用户或 Agent 修改 `other/` 或被排除的 Git 路径
- **THEN** 系统不创建对应的同步任务或 checkpoint 内容

### Requirement: Recovery is atomic and retryable

系统 SHALL 从各受管 scope（包括 `git`）的最近 checkpoint 原子重建工作区；`other/` 和被排除的生成物不属于恢复内容，恢复失败不得留下半恢复的受管目录。

#### Scenario: Recover a missing workspace

- **WHEN** 工作区目录缺失或为空且存在最近 checkpoint
- **THEN** 系统从独立存储拉取 checkpoint 的全部受管内容，原子切换后将工作区标记为 READY 并返回恢复时间

#### Scenario: Storage is unavailable during recovery

- **WHEN** 恢复时任一内容无法从独立存储读取
- **THEN** 系统进入可重试的 RECOVERING failed 状态，保留原有可用目录或空目录，不报告恢复成功

#### Scenario: Recover managed Git code

- **WHEN** Git 工作树目录缺失或为空且存在最近 checkpoint
- **THEN** 系统恢复未被排除的代码文件，并保持 `other/` 内容不受恢复流程管理
