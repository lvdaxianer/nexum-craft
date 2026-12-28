# Design

## Context

See `proposal.md` for the user-visible problem. 当前快速会话页面只把 `session` 查询参数传给聊天面板；重复点击同一行不会改变参数，因此不会触发面板已有的加载 watcher。聊天运行时的历史恢复又发生在共享 Chat Surface 内部，首次挂载失败时页面缺少可靠的再次进入路径。

快速会话创建时已经由服务端同步模型配置，但已有快速会话没有保存可用于模型同步的模型 ID 快照。快速会话的默认模型由平台当前启用模型解析，因此恢复执行时应重新读取当前启用模型，并在服务端完成同步。Runtime bridge 已经是所有 prompt 的受控边界，适合承接这个幂等同步动作。

## Goals / Non-Goals

**Goals:**

- 同一会话重复选择能够重新初始化聊天面板，并且旧请求结果不能覆盖新请求。
- 会话元数据请求失败或超时后，页面显示可操作的重试状态。
- 快速会话真正发送 prompt 前，Runtime 使用当前平台模型配置和凭据。
- 保留原平台会话、Runtime Session、历史消息和工作区，不创建替代会话。

**Non-Goals:**

- 不改变 Runtime 消息协议、SSE 协议、会话数据库结构或模型管理页面。
- 不在 GET 历史/状态请求中执行模型写入，不把 Key 传给浏览器或日志。
- 不修改项目工作区会话的既有绑定流程；本次只覆盖快速会话 bridge 的 prompt 交付边界。

## Decisions

### 1. 用 reload token 触发同一目标的显式恢复

在快速会话页面维护递增的恢复序号，并作为原始数字 prop 传给聊天面板。选择不同会话时仍由 session ID 驱动；选择同一会话时只递增恢复序号。聊天面板把该序号加入加载 watcher，每次恢复都会失效旧请求、清理前台目标并重新获取会话和 adapter。

相比直接给组件增加 `key`，reload token 不会让父级列表和路由状态重建，也可以继续使用已有的 request serial 防止旧异步结果覆盖新目标。

### 2. 给会话元数据加载设置有限超时并复用现有重试状态

快速会话详情请求使用一个带清理定时器的有限超时包装；超时与普通异常统一进入已有错误面板。错误面板保留当前标题和会话选择，并调用同一个恢复函数。聊天运行时仍由共享宿主负责挂载，恢复过程不创建第二个 Chat Surface。

### 3. 在 prompt bridge 边界惰性同步当前模型

在服务端新增内部 provisioner/gateway 能力，用当前平台启用的文本与多模态模型构造受控同步请求；快速会话 bridge 只在非归档会话的 prompt 写入前调用一次同步，再把原 prompt 请求转发给同一个 Runtime Session。GET 历史、状态、事件和模型目录请求不产生模型写入。

选择交付边界而不是新增浏览器可调用的“恢复模型”接口，是因为它能保证任何真正执行前都使用当前 Key，同时避免把 GET 变成有副作用请求，也不要求前端理解凭据同步细节。同步失败时不转发 prompt，沿用稳定的 Runtime 不可用错误；原会话数据不变，调用方可以重试。

### 4. 同步模型配置但不更新 Session Prompt

为 `NexumSessionGateway` 增加独立的模型同步操作，复用现有模型校验、解密和 Runtime upsert 逻辑，不复用会改变 Session Prompt 的 `updatePrompt`。这样 Key 轮换不会意外覆盖快速会话原有的 prompt 上下文。

## Risks / Trade-offs

- [每次 prompt 都会重复 upsert 当前模型] → Runtime upsert 保持幂等；只在 prompt 交付边界执行，历史/状态请求不增加写放大。
- [模型同步成功但随后 prompt 失败] → 同步是可重复的前置步骤，原会话仍存在，下一次 prompt 会再次同步并重试。
- [恢复序号触发旧 Chat Surface 释放] → 保留 request serial 和单一 runtime host 约束，测试重复点击时只允许一个活动目标。
- [前端元数据请求超时而 Runtime 仍可用] → 错误状态保留当前选择并提供重试，不删除会话或创建替代会话。

## Migration Plan

1. 先添加前端重复点击/超时恢复测试和后端 prompt 前模型同步测试，确认当前实现缺少预期调用。
2. 实现前端恢复序号与超时状态，再实现后端独立模型同步和 prompt bridge 前置调用。
3. 运行前端 focused test、类型检查、构建，以及后端 session service focused test 与模块测试。
4. 在现有登录态浏览器中点击同一会话两次，确认右侧历史重新出现；发送一条新消息确认旧会话继续使用当前模型配置。
5. 若部署后 Runtime 同步异常，回滚本次代码即可恢复旧的 bridge 转发逻辑；不需要数据库回滚或数据修复。
