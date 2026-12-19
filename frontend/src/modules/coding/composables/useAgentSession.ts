import { getCurrentInstance, onUnmounted, ref, shallowRef } from 'vue'
import { translate } from '@/i18n'

export type AgentTaskStatus = 'idle' | 'queued' | 'processing' | 'completed' | 'failed' | 'cancelled'
export type AgentConnectionStatus = 'connected' | 'reconnecting' | 'disconnected'
export type AgentMessageRole = 'user' | 'assistant' | 'tool'

export interface AgentMessage {
  id: string
  role: AgentMessageRole
  content: string
  timestamp: string
}

const AGENT_QUEUE_DELAY_MS = 140
const AGENT_PROCESSING_DELAY_MS = 360
const AGENT_RECONNECT_DELAY_MS = 240

/**
 * 等待指定时长以模拟异步 Agent 任务。
 * @param milliseconds 等待毫秒数
 * @return 等待完成的 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function wait(milliseconds: number) {
  return new Promise((resolve) => window.setTimeout(resolve, milliseconds))
}

/**
 * 创建统一结构的 Agent 消息。
 * @param id 消息标识
 * @param role 消息角色
 * @param content 消息内容
 * @return Agent 消息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createMessage(id: string, role: AgentMessageRole, content: string): AgentMessage {
  return { id, role, content, timestamp: translate('cd.mockJustNow') }
}

/**
 * 创建一个可取消、可重试并带连接状态的 Mock Agent 会话。
 * @return Agent 会话状态和操作方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function useAgentSession() {
  const messages = ref<AgentMessage[]>([
    { id: 'agent-welcome', role: 'assistant', content: translate('cd.mockWelcome'), timestamp: translate('cd.mockJustNow') },
  ])
  const taskStatus = shallowRef<AgentTaskStatus>('idle')
  const connectionStatus = shallowRef<AgentConnectionStatus>('connected')
  const statusMessage = shallowRef(translate('cd.mockWaiting'))
  const lastPrompt = shallowRef('')
  let taskRun = 0

  /**
   * 判断当前 Agent 是否正在处理任务。
   * @return 是否处于排队或处理中
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  const isBusy = () => taskStatus.value === 'queued' || taskStatus.value === 'processing'

  /**
   * 追加一条 Agent 消息并保持已有消息不变。
   * @param message 待追加消息
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function appendMessage(message: AgentMessage) {
    messages.value = [...messages.value, message]
  }

  /**
   * 将 Agent 任务置为完成并追加结果消息。
   * @param currentRun 当前任务序号
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function completeTask(currentRun: number) {
    taskStatus.value = 'completed'
    statusMessage.value = translate('cd.mockDone')
    appendMessage(createMessage(`assistant-${currentRun}`, 'assistant', translate('cd.mockDoneMsg')))
  }

  /**
   * 将 Agent 任务置为失败并追加恢复提示。
   * @param currentRun 当前任务序号
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function failTask(currentRun: number) {
    taskStatus.value = 'failed'
    statusMessage.value = translate('cd.mockFailed')
    appendMessage(createMessage(`failed-${currentRun}`, 'assistant', translate('cd.mockFailedMsg')))
  }

  /**
   * 驱动 Agent 任务经过排队、处理中和终态。
   * @param currentRun 当前任务序号
   * @param normalizedPrompt 规范化后的用户指令
   * @return 任务处理 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function processAgentTask(currentRun: number, normalizedPrompt: string) {
    await wait(AGENT_QUEUE_DELAY_MS)
    if (currentRun !== taskRun) return
    taskStatus.value = 'processing'
    statusMessage.value = translate('cd.mockAnalyzing')
    appendMessage(createMessage(`tool-${currentRun}`, 'tool', translate('cd.mockReading')))

    await wait(AGENT_PROCESSING_DELAY_MS)
    if (currentRun !== taskRun) return
    if (normalizedPrompt.includes('失败')) {
      failTask(currentRun)
      return
    }
    completeTask(currentRun)
  }

  /**
   * 提交一条 Agent 指令。
   * @param prompt 用户输入指令
   * @return 任务处理 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function sendMessage(prompt: string) {
    const normalizedPrompt = prompt.trim()
    if (!normalizedPrompt || isBusy() || connectionStatus.value !== 'connected') return

    const currentRun = ++taskRun
    lastPrompt.value = normalizedPrompt
    taskStatus.value = 'queued'
    statusMessage.value = translate('cd.mockQueued')
    appendMessage(createMessage(`user-${currentRun}`, 'user', normalizedPrompt))
    await processAgentTask(currentRun, normalizedPrompt)
  }

  /**
   * 取消当前排队或处理中的 Agent 任务。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function cancelTask() {
    if (!isBusy()) return
    taskRun += 1
    taskStatus.value = 'cancelled'
    statusMessage.value = translate('cd.mockCancelled')
    messages.value = [...messages.value, { id: `cancelled-${Date.now()}`, role: 'assistant', content: translate('cd.mockCancelledMsg'), timestamp: translate('cd.mockJustNow') }]
  }

  /**
   * 重试最近一次指令。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function retryTask() {
    if (lastPrompt.value) void sendMessage(lastPrompt.value)
  }

  /**
   * 建立 Agent 连接并恢复可用状态。
   * @return 重连 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function reconnect() {
    if (connectionStatus.value === 'reconnecting') return
    connectionStatus.value = 'reconnecting'
    statusMessage.value = translate('cd.mockReconnecting')
    await wait(AGENT_RECONNECT_DELAY_MS)
    connectionStatus.value = 'connected'
    statusMessage.value = translate('cd.mockReconnected')
  }

  /**
   * 断开 Agent 连接并终止正在运行的任务。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function disconnect() {
    if (isBusy()) {
      taskRun += 1
      taskStatus.value = 'failed'
    }
    connectionStatus.value = 'disconnected'
    statusMessage.value = translate('cd.mockDisconnected')
  }

  if (getCurrentInstance()) {
    onUnmounted(() => {
      taskRun += 1
    })
  }

  return { cancelTask, connectionStatus, disconnect, isBusy, lastPrompt, messages, reconnect, retryTask, sendMessage, statusMessage, taskStatus }
}
