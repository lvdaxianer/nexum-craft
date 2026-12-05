# 05 场景步骤链路与可观测性设计

> 目标：每个场景从「选择场景」到「结束归档」的每一步都是**有编号、有事件、有指标、有失败分支**的可观测步骤，支撑进度时间线、阶段漏斗和告警。

## 1. 统一步骤模型

### 1.1 步骤定义

每个场景 = 有序步骤序列。步骤分三类：

| 类别 | 前缀 | 说明 |
|---|---|---|
| 公共前导 | S0–S3 | 所有场景相同：选场景 → 配资源 → 选模型 → 初始化 Saga |
| 场景主循环 | S4… | 各场景不同，本文逐场景定义 |
| 公共收尾 | 结束态 | 每个场景必须有**显式终态**：`DONE`（完成）/ `ARCHIVED`（归档）/ `ABORTED`（中止），不允许"没有结束"的场景 |

每个步骤声明六要素：

```
step {
  id:          "DELIVERY.S6"           # 场景键.步骤号
  name:        "PRD 生成与审核"
  actor:       user | system | agent   # 主要责任方
  entry:       进入条件（前序步骤完成 / 审核通过）
  events:      本步骤产生的事件类型清单
  failure:     失败分支与恢复动作
  ui:          用户可见的位置（向导 / 阶段条 / 消息流 / 产物区 / 时间线）
}
```

### 1.2 统一事件模型（可观测性的地基）

所有步骤事件写入同一张 `step_event` 表（只追加，与审计同事务）：

```
step_event {
  trace:   { projectId, workspaceId, roundId?, sessionId?, scenarioKey }
  stepId:  "DELIVERY.S6"
  seq:     单调序号（同一 trace 内）
  type:    事件类型（见 1.3 枚举）
  actor:   user:{id} | system | agent:{runId}
  durationMs, payload(json 摘要，不含正文), createdAt
}
```

**UI 落点**：项目 / 工作区页提供「进度时间线」视图，按 trace 渲染步骤流水；聚合层按 `stepId` 产出耗时、成功率、驳回率，供场景看板与告警使用。

![场景步骤可观测性管道](assets/observability-pipeline.png)

### 1.3 事件类型枚举（全场景共用）

| 类别 | 事件 |
|---|---|
| 向导 | `scenario.selected` `wizard.step_completed` `provisioning.submitted` |
| 初始化 Saga | `step.entered` `step.completed` `step.failed`（payload 带 failed_step）`provisioning.ready` |
| 资料 | `material.uploaded` `material.deleted` |
| 产物 | `artifact.generation_started` `artifact.versioned`（version, sha256）`artifact.exported` |
| 审核 | `review.requested` `review.approved` `review.rejected`（comment 长度，不含正文） |
| 执行 | `execution.started` `execution.finished`（exitCode, durationMs, logBytes）`execution.timeout` `execution.cancelled` |
| 部署 | `deploy.started` `deploy.healthy` `deploy.unhealthy` `deploy.accepted` |
| 会话 | `session.created` `session.resumed` `message.sent` `agent.run_started` `agent.run_finished` `agent.run_cancelled` |
| 调度 | `schedule.enabled` `schedule.paused` `run.started`（trigger: cron/manual）`run.finished` `notify.sent` `notify.failed` |
| 收尾 | `round.completed` `scenario.done` `scenario.archived` `scenario.aborted` |

### 1.4 公共前导步骤（S0–S3，所有场景共享）

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S0 | 选择场景 | user | `scenario.selected` | — |
| S1 | 配置资源 | user | `wizard.step_completed` | 根目录不合格 → 表单禁用（`ROOT_INVALID`） |
| S2 | 选择模型 | user | `wizard.step_completed` | 模型加载失败 → 保留输入可重试 |
| S3 | 初始化 Saga | system | `step.entered/completed/failed` × 5 checkpoint、`provisioning.ready` | 见 [03 文档](03-lifecycles-and-exceptions.md) 状态机；断点续跑 |

---

## 2. 🚀 代码交付（DELIVERY）

![2. 🚀 代码交付步骤链路](assets/pipeline-delivery.png)

**终态**：`round.completed` →（开新一轮 或 `scenario.done`）→ `scenario.archived`

| 步骤 | 名称 | actor | 进入条件 | 关键事件 | 失败分支 |
|---|---|---|---|---|---|
| S4 | 原始需求材料 | user | provisioning.ready | `material.uploaded`（进入 references/raw） | 上传失败可重传（原子写入，无半成品） |
| S5 | 需求分析 | agent+user | S4 至少 1 份资料 | `artifact.generation_started` → `artifact.versioned` → `review.approved/rejected` | 生成中断 → 半成品不落版本，可重新生成 |
| S6 | PRD | agent+user | S5 审核通过 | 同上 | 驳回 → 原地升版本 vN+1，旧版保留可 diff |
| S7 | OpenSpec | agent+user | S6 审核通过 | 同上 | 同上 |
| S8 | 开发 | agent | S7 审核通过 | `agent.run_started/finished`、commit 记录（sha 入 payload） | Agent 失控 → 超时/熔断/可终止；终止后可续跑 |
| S9 | 测试 | system+user | S8 完成 | `execution.started/finished(timeout)`、证据落库 | 失败 → 停在 S9，修复后重新执行（新 execution 记录） |
| S10 | 部署与验收 | system+user | S9 通过 | `deploy.started/healthy/accepted` | 健康检查失败 → `deploy.unhealthy`，可回滚重部署 |
| S11 | 轮次完成 | user | S10 验收 | `round.completed` | — |
| S12 | 结项 / 新一轮 | user | S11 | `scenario.done` 或新 Round（新 Session，事件流新 trace） | — |

**核心指标**：各阶段耗时分布、一次通过率（首轮审核通过占比）、驳回次数/阶段、测试失败率、Round 总周期。
**阶段漏斗**：S5→S10 每步的进入数 / 通过数 / 驳回数 / 放弃数。

---

## 3. 💬 AI 问答（QA）

![3. 💬 AI 问答步骤链路](assets/pipeline-qa.png)

**终态**：无强制结束；用户手动 `scenario.archived`（或删除走软删流程）。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | 资料上传（可多次） | user | `material.uploaded` | 超限/格式拒绝 → 消息级错误，不影响会话 |
| S5 | 长期问答循环 | agent+user | `message.sent`、`agent.run_*`、`session.resumed`（刷新找回） | 模型失效 → `MODEL_UNAVAILABLE` + 更换模型动作；上下文超长 → 摘要压缩提示 |
| S6 | 归档 | user | `scenario.archived`（会话转只读） | — |

**核心指标**：活跃天数、消息量/日、资料数量与总量、会话恢复成功率（`session.resumed` / 打开次数）。
**观测要点**：问答没有阶段漏斗，健康度看「沉默率」——创建后 7 天无消息的项目占比。

---

## 4. 🔍 代码分析（ANALYSIS，只读）

![4. 🔍 代码分析步骤链路](assets/pipeline-analysis.png)

**终态**：报告导出后 `scenario.done` → `scenario.archived`。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | 仓库挂载（只读 clone） | system | `step.completed`（clone 耗时、repo 规模入 payload） | clone 失败 → 可重试或更换来源；SSRF 白名单拦截直接拒绝 |
| S5 | 自动扫描概况 | agent | `artifact.versioned`（概况卡片，payload 带文件数/模块数） | 扫描超时 → 部分结果 + 标注 |
| S6 | 分析任务循环 | agent+user | 快捷动作或自由提问 → `artifact.versioned`（报告 v N）→ 可选 `review.*` | 同 S5；报告不落版本于中断时 |
| S7 | 报告导出 | user | `artifact.exported`（格式入 payload） | — |
| S8 | 结项归档 | user | `scenario.done` → `scenario.archived` | — |

**核心指标**：每类报告（架构/模块地图/技术债）的生成次数与采纳率、扫描耗时、导出率。

---

## 5. 📝 文档创作（DOC）

![5. 📝 文档创作步骤链路](assets/pipeline-doc.png)

**终态**：定稿导出后 `scenario.done` → `scenario.archived`。

| 步骤 | 名称 | actor | 进入条件 | 关键事件 | 失败分支 |
|---|---|---|---|---|---|
| S4 | 资料上传 | user | ready | `material.uploaded` | 同 QA |
| S5 | 大纲 | agent+user | S4 | `artifact.versioned` → `review.*` | 驳回原地升版 |
| S6 | 初稿 | agent+user | S5 通过 | 同上（多版本常见） | 同上 |
| S7 | 评审定稿 | user | S6 通过 | `review.approved`（定稿版打 `final` 标记） | — |
| S8 | 导出 | user | S7 | `artifact.exported`（Word/PDF） | 导出失败可重试，不影响定稿版本 |
| S9 | 归档 | user/system | S8 | `scenario.done` → `scenario.archived` | — |

**核心指标**：各阶段版本数（衡量返工）、大纲→定稿周期、导出格式分布。

---

## 6. 🧩 原型快速验证（PROTO，后置）

![6. 🧩 原型快速验证步骤链路](assets/pipeline-proto.png)

**终态**：`scenario.done`（保留原型包）→ `scenario.archived`。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | 需求描述 | user | `message.sent`（首条即需求） | — |
| S5 | 页面生成 + 预览部署 | agent+system | `agent.run_*` → `deploy.started/healthy`（轻量：只有预览，无测试无验收） | 部署失败 → 保留代码，重试部署 |
| S6 | 迭代循环 | agent+user | 反馈 → 重新生成 → 预览更新（`deploy.*` 重复，`iteration` 计数入 payload） | 同 S5 |
| S7 | 结束 | user | `scenario.done`（原型包可导出） | — |

**核心指标**：迭代次数（衡量一次成型率）、预览链接访问量（可选）、生成到可预览耗时。

---

## 7. 📊 数据分析报告（DATA，后置）

![7. 📊 数据分析报告步骤链路](assets/pipeline-data.png)

**终态**：报告导出后 `scenario.done` → `scenario.archived`。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | 数据接入 | user+system | `material.uploaded` → `dataset.profiled`（表结构/行数入 payload） | 格式不支持/超大 → 明确拒绝原因 |
| S5 | 分析循环 | agent+system | 提问 → 生成脚本 → `execution.started/finished`（沙箱：exitCode、durationMs、rows）→ 图表消息卡片 | 沙箱超时/内存超限 → 失败证据 + 修改建议 |
| S6 | 报告汇编 | agent+user | `artifact.versioned` → 可选 `review.*` | 同产物通用 |
| S7 | 导出归档 | user | `artifact.exported` → `scenario.done` | — |

**核心指标**：脚本执行成功率、平均分析轮次（提问数/报告）、沙箱资源峰值。

---

## 8. ⏱ 定时智能巡检（CRON，后置）

![8. ⏱ 定时智能巡检步骤链路](assets/pipeline-cron.png)

**终态**：`schedule.paused`（可恢复）或 `scenario.archived`。唯一"运行不依赖用户在场"的场景。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | 任务定义 | user | `wizard.step_completed`（模板、参数、调度计划、通知渠道） | 计划表达式非法 → 表单校验 |
| S5 | 启用调度 | user+system | `schedule.enabled` | — |
| S6 | 运行循环 | system+agent | 每次运行 = 独立 trace：`run.started(cron/manual)` → `agent.run_*` → `artifact.versioned`（运行报告）→ `notify.sent` → `run.finished(status, duration)` | 运行失败 → `run.finished(failed)` + 告警；**漏跑检测**：预期 run.started 未出现即告警；通知失败 → `notify.failed` 重试 |
| S7 | 暂停 / 恢复 | user | `schedule.paused/enabled` | — |
| S8 | 停用归档 | user | `scenario.archived`（历史运行记录只读） | — |

**核心指标**：运行成功率、平均耗时、漏跑次数、通知到达率。**运行记录 = 只读会话回放**，天然复用会话观测。

---

## 9. 🛠 Skill 开发工坊（SKILL，后置）

![9. 🛠 Skill 开发工坊步骤链路](assets/pipeline-skill.png)

**终态**：发布成功 `scenario.done`；或放弃 `scenario.aborted`。

| 步骤 | 名称 | actor | 关键事件 | 失败分支 |
|---|---|---|---|---|
| S4 | Skill 初始化 | user | `step.completed`（空白/模板/导入） | — |
| S5 | 开发调试循环 | agent+user | `agent.run_*`、`execution.finished`（试运行：触发参数与结果摘要入 payload） | 试运行失败 → 证据回流会话继续修 |
| S6 | 评测 | system+user | `execution.finished`（评测集逐条结果）→ `artifact.versioned`（评分报告） | 评分不达标 → 回 S5（事件上体现为回边） |
| S7 | 提交发布 | user | `review.requested`（直通 Skill 广场待审核，复用版本审核流） | — |
| S8 | 广场审核 | 审核人 | `review.approved` → 发布 / `review.rejected` → **回边到 S5**（带驳回意见） | — |
| S9 | 结束 | system | `scenario.done` / `scenario.aborted` | — |

**核心指标**：提交前平均试运行次数、评测一次达标率、广场审核通过率、驳回回流周期。

---

## 10. 观测落地清单

1. **MVP 必做**：`step_event` 表 + 统一事件模型（1.2/1.3）+ 项目维度进度时间线 + `step.failed` 告警。DELIVERY 与 QA 两个场景的事件全量接入。
2. **MVP 简化**：指标先只做"每步耗时 + 失败率"两个聚合，看板用 SQL 直查，不建独立指标服务。
3. **后置**：场景看板（阶段漏斗、驳回率趋势）、漏跑检测、预览访问量、告警渠道配置化。
4. **红线**：事件 payload 只放摘要与度量（版本号、sha、耗时、计数），**不放产物正文与会话内容**——观测管道不是数据泄漏通道；事件与审计同事务，写失败即业务失败。

## 11. 各场景终态一览（可观测性的锚点）

| 场景 | 正常终态 | 异常终态 | "卡住"判定（告警用） |
|---|---|---|---|
| 代码交付 | `scenario.done`（验收后） | `scenario.aborted` | 阶段停留 > N 天且有待审核产物 |
| AI 问答 | `scenario.archived`（手动） | — | 无（允许长期静默） |
| 代码分析 | 报告导出后 `done` | `aborted` | 挂载后 7 天无任何报告 |
| 文档创作 | 定稿导出后 `done` | `aborted` | 评审态停留 > N 天 |
| 原型验证 | `done`（导出原型包） | `aborted` | 部署失败未重试 > N 天 |
| 数据分析 | 报告导出后 `done` | `aborted` | 沙箱连续失败 ≥ 3 次 |
| 定时巡检 | `archived`（停用后） | — | 漏跑 ≥ 1 次 / 连续失败 ≥ 3 次 |
| Skill 工坊 | 发布成功 `done` | `aborted` | 评测不达标停留 > N 天 |
