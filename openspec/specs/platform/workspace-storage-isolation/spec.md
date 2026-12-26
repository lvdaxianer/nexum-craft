# platform/workspace-storage-isolation Specification

## Purpose

为同一项目的多个分支工作区提供彼此独立的完整文件视图和运行边界，在保证 AI 修改、编译产物与热更新不互相污染的前提下复用未修改的源码存储。

## Requirements

### Requirement: Each workspace exposes an independent complete file view

系统 SHALL 为每个工作区提供基于其分支基线和自身修改的完整文件视图；一个工作区的新增、修改、删除或重命名 SHALL 不改变其它工作区的文件视图。

#### Scenario: Two workspaces read the same baseline file

- **WHEN** 两个工作区基于同一分支基线且都未修改 `src/App.vue`
- **THEN** 两个工作区均能读取该文件，且系统无需为每个工作区各保存一份未修改文件

#### Scenario: One workspace modifies a baseline file

- **WHEN** 工作区 A 修改 `src/App.vue` 而工作区 B 未修改该文件
- **THEN** A 读取修改后的内容，B 继续读取基线内容，基线本身保持不变

#### Scenario: One workspace deletes a baseline file

- **WHEN** 工作区 A 删除基线中的 `src/App.vue`
- **THEN** A 的文件视图不再显示该文件，B 仍能读取该文件

### Requirement: Workspace storage uses immutable branch baselines and private changes

系统 SHALL 将分支基线作为不可写的版本化来源，并将工作区的修改保存到该工作区独立的可写边界；相同基线可以被多个工作区复用，不同分支基线不得被错误地混用。

#### Scenario: Workspaces share an identical commit baseline

- **WHEN** 多个工作区指向同一个 commit
- **THEN** 系统允许它们复用同一只读基线，且每个工作区仍拥有独立修改边界

#### Scenario: Workspaces use different branch baselines

- **WHEN** 两个工作区指向不同 commit 或分支
- **THEN** 每个工作区读取自身分支基线和自身修改，不把两个分支内容合成为一个工作区版本

### Requirement: Builds and runtime state are isolated per workspace

系统 SHALL 为每个工作区隔离构建产物、开发服务器、运行进程、端口、日志、临时文件和可写依赖目录；多个工作区 SHALL 可以并行编译或运行。

#### Scenario: Concurrent builds do not overwrite each other

- **WHEN** 工作区 A 和 B 同时执行项目构建
- **THEN** 两个构建分别读取自己的文件视图并写入自己的产物，A 的构建结果不覆盖 B 的结果

#### Scenario: Concurrent development servers stay isolated

- **WHEN** 工作区 A 和 B 同时启动 Vue/Vite 开发服务器
- **THEN** 每个服务器绑定独立工作区、端口和 HMR 通道，浏览器只收到当前工作区的热更新

### Requirement: Workspace file changes are scoped and observable

系统 SHALL 能发现工作区文件的新增、修改、删除和重命名，并将变化限制在对应工作区；文件变化通知 SHALL 可用于更新文件树、刷新差异状态和触发该工作区的增量开发构建。

#### Scenario: AI changes a file through a terminal command

- **WHEN** AI 通过终端命令修改工作区 A 的 `src/App.vue`
- **THEN** 系统发现 A 的该路径发生变化并通知 A 的开发构建链路，不通知工作区 B 的链路

#### Scenario: Atomic save is observed as one file change

- **WHEN** 编辑器或工具通过临时文件写入后重命名替换目标文件
- **THEN** 系统最终识别目标路径的内容变化，不要求 AI 显式上报文件路径
