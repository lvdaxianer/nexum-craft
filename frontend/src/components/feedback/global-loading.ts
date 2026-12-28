import { readonly, shallowRef } from 'vue'

const SHOW_DELAY_MS = 180
const HIDE_DELAY_MS = 120
export const GLOBAL_LOADING_WATCHDOG_MS = 15_000

interface ActiveLoadingTask {
  source: string
  startedAt: number
  watchdogTimer: ReturnType<typeof setTimeout>
}

export interface GlobalLoadingTaskSnapshot {
  id: number
  source: string
  startedAt: number
}

export interface GlobalLoadingSnapshot {
  pendingCount: number
  tasks: GlobalLoadingTaskSnapshot[]
}

const pendingCount = shallowRef(0)
const visible = shallowRef(false)
const loadingText = shallowRef('')
const activeTexts = new Map<number, string>()
const activeTasks = new Map<number, ActiveLoadingTask>()
let nextTaskId = 0
let showTimer: ReturnType<typeof setTimeout> | undefined
let hideTimer: ReturnType<typeof setTimeout> | undefined

function syncLoadingText(): void {
  let latest = ''
  for (const text of activeTexts.values()) {
    if (text) latest = text
  }
  loadingText.value = latest
}

/**
 * 开始一次全局全屏 Loading，可用于 API 请求或任意异步操作。
 * 多处并发调用共享同一计数与遮罩，全部停止后才关闭。
 *
 * @param text 可选的自定义加载文案，不传则显示默认“正在加载”
 * @param source 可选的非敏感任务来源，用于诊断卡住的请求
 * @returns 只应调用一次的停止函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function beginGlobalLoading(text?: string, source?: string): () => void {
  const taskId = ++nextTaskId
  if (text?.trim()) activeTexts.set(taskId, text.trim())
  pendingCount.value += 1
  syncLoadingText()
  clearTimeout(hideTimer)
  if (pendingCount.value === 1) {
    clearTimeout(showTimer)
    showTimer = setTimeout(() => {
      if (pendingCount.value > 0) visible.value = true
    }, SHOW_DELAY_MS)
  }

  let stopped = false
  const stop = () => {
    if (stopped) return
    stopped = true
    const activeTask = activeTasks.get(taskId)
    if (activeTask) clearTimeout(activeTask.watchdogTimer)
    activeTasks.delete(taskId)
    activeTexts.delete(taskId)
    pendingCount.value = Math.max(0, pendingCount.value - 1)
    syncLoadingText()
    if (pendingCount.value > 0) return
    clearTimeout(showTimer)
    showTimer = undefined
    if (!visible.value) return
    clearTimeout(hideTimer)
    hideTimer = setTimeout(() => {
      visible.value = false
      hideTimer = undefined
    }, HIDE_DELAY_MS)
  }

  activeTasks.set(taskId, {
    source: source?.trim() || 'unknown',
    startedAt: Date.now(),
    watchdogTimer: setTimeout(stop, GLOBAL_LOADING_WATCHDOG_MS),
  })

  return stop
}

/**
 * 在共享的全屏 Loading 下执行任意异步操作，完成或抛错后自动释放。
 *
 * @param task 要执行的异步操作
 * @param text 可选的自定义加载文案
 * @returns task 的执行结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
export async function withGlobalLoading<T>(task: () => T | Promise<T>, text?: string): Promise<T> {
  const stop = beginGlobalLoading(text)
  try {
    return await task()
  } finally {
    stop()
  }
}

export const globalLoadingVisible = readonly(visible)
export const globalLoadingPendingCount = readonly(pendingCount)
export const globalLoadingText = readonly(loadingText)

export function getGlobalLoadingSnapshot(): GlobalLoadingSnapshot {
  return {
    pendingCount: pendingCount.value,
    tasks: Array.from(activeTasks.entries()).map(([id, task]) => ({
      id,
      source: task.source,
      startedAt: task.startedAt,
    })),
  }
}
