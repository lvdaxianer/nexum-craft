# 08 Token 计量与智能知识飞轮（RSI）

> 两个战略级能力：把"用了多少"算清楚（Token 计量），把"学到什么"沉淀下来反哺工作（知识飞轮）。
> 两者共享同一条地基：会话绑定 trace（project/workspace/session/user）+ `step_event` 观测管道 + 产物审核流。

## 一、Token 计量与统计

### 1. 计量模型

每一次模型调用产生一条用量记录，**归属信息来自会话绑定的 trace，客户端不可伪造**：

```
token_usage {
  id, platform_id
  user_id                      # 发起人（个人维度）
  project_id, workspace_id     # 项目维度
  session_id, round_id?        # 溯源到会话与轮次
  model_id, model_type         # 文本 / 多模态
  source                       # CHAT | AGENT_RUN | STAGE_GENERATE | EVAL | KNOWLEDGE_EXTRACT
  prompt_tokens, completion_tokens, total_tokens
  latency_ms, created_at
}
```

- **埋点位置**：Nexum Runtime 是唯一的模型出口，在 Runtime 落 `message/event` 时同步记录 usage，经桥接回传业务库；业务侧不允许旁路调用模型。
- **聚合**：`token_usage_daily`（日 × 项目 × 用户 × 模型 物化汇总），明细表只追加、汇总表可重算。
- **成本**：单价配置在模型管理（已有模型广场），成本 = Σ tokens × 单价，展示层计算，不落库避免价格变更失真。

### 2. 统计与展示

| 视图 | 内容 | 位置 |
|---|---|---|
| 个人用量 | 今日/本月 tokens、按模型分布、按项目分布 | 个人中心（新增） |
| 项目用量 | 项目累计与趋势、按工作区/轮次/阶段拆分 | 项目详情「用量」页签 |
| 平台总览 | 全平台趋势、Top 项目/用户、模型占比 | 工作台统计卡 + 平台设置 |

API：`GET /stats/tokens?dimension=project|user|platform&from&to&groupBy=day|model`

### 3. 配额联动（呼应异常场景 14）

平台 / 项目 / 个人三级配额（`platform_settings` 扩展）：接近阈值横幅提醒，超限后新会话/新生成拒绝并给出申请入口；查询类操作（浏览、终端只读命令）不受限。

## 二、智能知识飞轮（RSI）

### 1. 飞轮闭环

```
工作产生 ──→ 知识萃取 ──→ 知识入库 ──→ 工作消费 ──→ 质量提升
（会话/产物/  （Agent 摘要    （组织知识库    （检索注入     （一次通过率↑
  审核/执行）   + 人工确认）    向量化+元数据）  新会话/新轮次）  驳回率↓ → 更多工作）
```

### 2. 知识来源（全部来自已有事件流，零额外录入）

| 来源 | 事件锚点 | 知识类型 |
|---|---|---|
| 审核**通过**的产物（PRD/OpenSpec 定稿、报告） | `review.approved` | 正样本：结构与范式 |
| 审核**驳回**意见 | `review.rejected` | 负样本：常见缺陷与红线 |
| 测试/部署失败证据 | `execution.finished(failed)` | 故障模式与修复路径 |
| 会话中的人工纠正 | `message.sent`（标记） | 领域偏好与约定 |
| Skill 使用与评分 | Skill 试运行/评测 | 工具最佳实践 |

### 3. 数据模型

```
knowledge_item {
  id, platform_id
  scope            # PLATFORM | PROJECT | WORKSPACE
  source_type      # ARTIFACT | REVIEW_COMMENT | EXECUTION_EVIDENCE | MESSAGE
  source_id        # 溯源（可回查原文）
  title, summary   # Agent 萃取，人工可改写
  scenario_key, stage, tags
  embedding_ref    # 向量索引引用
  status           # PENDING(待确认) | CONFIRMED | RETIRED
  confirmed_by, created_at
}
```

- **萃取管道**：`review.approved` 等事件触发 → Agent 生成摘要与标签（这条调用本身记入 token_usage，source=KNOWLEDGE_EXTRACT）→ 默认 `PENDING`，项目 owner 一键确认后入检索池；组织可配置"自动确认"白名单。
- **检索消费**：新会话/新轮次初始化时，按 `scenario_key + stage + 项目` 检索 Top-K 知识注入系统上下文；生成产物时引用相似历史产物（"参考上一轮的 PRD 结构"）。注入的知识条目随消息落库，可解释"这次生成参考了什么"。

### 4. RSI（Recursive Self-Improvement）层

飞轮转起来之后的平台级复盘，**人审后生效，永不自动改生产配置**：

1. **指标复盘**：按周期聚合驳回率、一次通过率、执行失败率（05 文档的指标体系直接复用）。
2. **改进建议生成**：Agent 分析高驳回阶段的负样本知识，产出三类建议——
   - 提示词/模板优化（阶段生成模板）
   - Skill 改进或新建建议（直通 Skill 工坊）
   - 流程调整建议（如某阶段审核要点清单）
3. **人工评审生效**：建议以"变更提案"形式进入平台设置，管理员确认后生效，效果用下一周期的同指标验证——形成 RSI 的度量闭环。

### 5. 里程碑拆分

| 阶段 | 内容 | 依赖 |
|---|---|---|
| M1 Token 计量 | Runtime usage 埋点 + token_usage 表 + 项目/个人统计页 | 会话绑定 trace（已有） |
| M2 配额 | 三级配额 + 超限降级 | M1 |
| M3 知识沉淀 | 萃取管道 + knowledge_item + 人工确认 | 产物审核事件（已有） |
| M4 知识消费 | 检索注入 + 引用可解释 | M3 + 向量索引选型 |
| M5 RSI 复盘 | 指标复盘 + 改进建议 + 人审生效 | M4 + 05 指标体系 |

**待拍板**：向量索引选型（pgvector / 独立向量库）；知识跨项目共享的默认边界（建议默认项目级，平台级需管理员提升）；萃取确认是强制还是可配置自动。
