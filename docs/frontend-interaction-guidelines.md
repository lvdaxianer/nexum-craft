# 前端交互规范

## 全局 Loading

- 所有 API 请求统一经过 `frontend/src/api/client.ts`，由 `beginGlobalLoading()` 维护全局请求计数。
- 全局 Loading 使用 `GlobalLoadingIndicator.vue` 展示为 Element Plus 全屏居中 Loading 遮罩（`ElLoading.service`），不再使用顶部横幅。
- 请求开始后约 180ms 才展示，避免短请求闪烁；所有请求结束后延迟关闭，避免并发请求造成状态抖动。后台轮询请求必须传 `skipGlobalLoading: true`。
- 除 `ApiClient` 自动接入外，页面、store 或其他非请求异步操作统一复用 `frontend/src/components/feedback/global-loading.ts` 导出的方法，不要自行再写全屏遮罩：
  - `beginGlobalLoading(text?): () => void`：手动开始，返回的停止函数必须放在 `finally` 中调用；支持传入自定义文案（如 `'导出中…'`）。
  - `withGlobalLoading(task, text?): Promise<T>`：自动包裹异步操作，完成或抛错都会释放 Loading。并发调用共享同一计数与遮罩，不会互相提前关闭。
- 发起请求的按钮仍需保留局部 Loading 和禁用状态，防止重复提交并明确反馈具体操作。
- 失败、超时或取消后必须恢复可操作状态，并保留当前页面内容和用户输入。

## 高风险操作确认

- 删除、停用、撤销授权、公开发布、恢复快照、取消任务、停止 Agent 和退出登录等高风险操作必须先确认，单击操作按钮不能直接发请求。
- 统一使用 `frontend/src/components/feedback/ActionConfirmPopover.vue`，以触发按钮为锚点，不使用整页遮罩。
- 气泡支持点击外部和 Escape 关闭，并在视口边缘自动翻转；请求进行中禁止关闭。
- 确认按钮在请求期间持续 Loading 并禁用，气泡不得提前关闭。
- 操作成功后才关闭气泡并更新列表；失败时保留气泡，展示可读错误并支持重试。
- 破坏性操作使用 `danger` 样式，文案必须说明后果。

## 列表与刷新

- 刷新期间保留已有内容，不用 Loading 条件卸载整个列表。
- 首次加载无数据时可以展示空白 Loading 状态；已有数据刷新时使用全局 Loading 和局部刷新反馈。
- 状态更新成功后优先合并受影响的稳定 ID，不默认重新请求整个列表。

## 可访问性

- 全局 Loading 使用 `role="status"` 和 `aria-live="polite"`。
- 错误、成功和进行中状态必须以文本呈现，不能只依赖颜色。
- 气泡请求进行中禁止通过点击外部或 Escape 关闭，完成后恢复正常关闭行为。
