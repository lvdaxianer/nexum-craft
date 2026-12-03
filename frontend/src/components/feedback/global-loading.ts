import { readonly, shallowRef } from 'vue'

const SHOW_DELAY_MS = 180
const HIDE_DELAY_MS = 120

const pendingCount = shallowRef(0)
const visible = shallowRef(false)
let showTimer: ReturnType<typeof setTimeout> | undefined
let hideTimer: ReturnType<typeof setTimeout> | undefined

/**
 * 开始一次全局异步操作。
 *
 * @returns 只应调用一次的停止函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function beginGlobalLoading(): () => void {
  pendingCount.value += 1
  clearTimeout(hideTimer)
  if (pendingCount.value === 1) {
    clearTimeout(showTimer)
    showTimer = setTimeout(() => {
      if (pendingCount.value > 0) visible.value = true
    }, SHOW_DELAY_MS)
  }

  let stopped = false
  return () => {
    if (stopped) return
    stopped = true
    pendingCount.value = Math.max(0, pendingCount.value - 1)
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
}

export const globalLoadingVisible = readonly(visible)
export const globalLoadingPendingCount = readonly(pendingCount)
