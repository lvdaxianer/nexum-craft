# Nexum Craft 产品设计文档

> 云端一体化 AI 工作平台 · 浏览器即客户端 · 服务端全权持久化
>
> 状态：设计评审稿 v1（2026-12）· 本文档集由需求讨论沉淀而来，作为后续 OpenSpec 变更的输入。

## 一句话定位

用户通过浏览器完成 **项目管理 → 资料问答 → 需求分析 → PRD → OpenSpec → 开发 → 测试 → 部署验收** 的完整工作；刷新页面、重新登录、更换设备后一切照旧——所有状态都在服务端。

## 文档地图

| 文档 | 内容 | 关键图 |
|---|---|---|
| [01 场景与交互设计](01-scenarios-and-interaction.md) | 场景模板体系、入口设计、三插槽会话工作台、各场景交互细节 | 创建向导、工作台骨架、两类会话页原型图 |
| [02 领域模型与接口](02-domain-model-and-api.md) | 实体关系、数据模型、API 边界、平台目录结构 | 领域关系图 |
| [03 生命周期与异常场景](03-lifecycles-and-exceptions.md) | 创建项目状态机（Saga）、会话生命周期、53 条异常场景速查 | 创建状态机图 |
| [04 MVP 与待决事项](04-mvp-and-decisions.md) | MVP 拆分、一致性三件套、场景扩展顺序、待拍板决策清单 | — |
| [05 场景步骤链路与可观测性](05-scenario-pipelines.md) | 8 个场景从选择到结束的完整步骤定义、统一事件模型、指标与终态 | 可观测性事件管道图 |
| [06 工作区终端](06-workspace-terminal.md) | xterm.js + 白名单解释器、虚拟根路径沙箱、命令协议与上传通道 | 终端执行时序图 |
| [08 Token 计量与知识飞轮](08-token-metering-and-knowledge-flywheel.md) | 项目/个人维度 Token 统计、配额、知识沉淀与 RSI 复盘闭环 | — |
| [09 工作区版本管理与可恢复存储](09-workspace-versioning-and-recovery.md) | 非 Git 依赖的版本快照（v1 基线 + 可配上限）、manifest/blob 内容寻址存储、dinghai 异步同步与磁盘恢复、diff 交互 | 资源面板、版本时间线、差异对比原型图 |

## 三条核心设计主张

1. **场景 = 流水线模板 + 资源组合**：项目类型不是枚举，是可扩展的场景模板；所有场景共用同一个会话工作台外壳。
2. **会话由业务生命周期管理**：会话不按页面创建，由项目初始化 / 新交付轮次 / Fork 触发；页面刷新只负责找回，不负责新建。
3. **一致性三件套**：幂等（所有创建/执行入口）、对账（业务库 ↔ Runtime ↔ 文件系统）、乐观锁（审核与状态流转）——这是 MVP 的验收底线。

## 图片资产

`assets/` 下为设计原型图（HTML 渲染截图）与架构图（archify 渲染）：

- `wizard-scenario-select.png` — 新建项目向导·场景选择
- `workbench-shell.png` — 会话工作台三插槽骨架
- `session-code-delivery.png` — 代码交付会话页原型
- `session-code-analysis.png` — 代码分析会话页原型
- `project-creation-lifecycle.png` — 创建项目初始化状态机
- `domain-relations.png` — 领域模型三方关系
- `observability-pipeline.png` — 场景步骤可观测性事件管道
- `pipeline-delivery.png` / `pipeline-qa.png` / `pipeline-analysis.png` / `pipeline-doc.png` — MVP 及首批场景的步骤链路图
- `pipeline-proto.png` / `pipeline-data.png` / `pipeline-cron.png` / `pipeline-skill.png` — 后置场景的步骤链路图
- `session-3col-*.png` — 三栏会话工作台原型（默认/左栏展开/终端展开）
- `terminal-exec-sequence.png` — 终端命令执行与路径沙箱时序
- `workspace-versioning/mockup.html` — 工作区版本管理交互原型（浏览器直接打开）
- `workspace-versioning/shot-1.png` / `shot-2.png` / `shot-3.png` — 资源面板（同步状态+版本入口）、版本时间线、差异对比原型图
