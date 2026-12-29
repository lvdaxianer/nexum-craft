import { onBeforeUnmount } from 'vue'
import { reloadCurrentPage } from '@/utils/browser'

export const PAGE_RELOAD_DELAY_MS = 1000

/**
 * 页面刷新调度器接口。
 */
export interface PageReloadScheduler {
  scheduleReload: () => void
  cancelScheduledReload: () => void
}

/**
 * 创建延迟页面刷新调度器，并在组件卸载时自动取消未执行的定时器。
 *
 * @param reload - 执行页面刷新的回调
 * @param delayMs - 自动刷新的延迟毫秒数
 * @return 页面刷新调度方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function usePageReloadScheduler(
  reload: () => void = reloadCurrentPage,
  delayMs: number = PAGE_RELOAD_DELAY_MS,
): PageReloadScheduler {
  let timer: ReturnType<typeof setTimeout> | undefined

  /**
   * 取消尚未触发的自动刷新定时器。
   *
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function cancelScheduledReload(): void {
    if (timer !== undefined) {
      clearTimeout(timer)
      timer = undefined
    }
  }

  /**
   * 重新安排一次延迟自动刷新，重复调用会覆盖旧的定时器。
   *
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function scheduleReload(): void {
    cancelScheduledReload()
    timer = setTimeout(() => {
      timer = undefined
      reload()
    }, delayMs)
  }

  onBeforeUnmount(cancelScheduledReload)

  return { scheduleReload, cancelScheduledReload }
}
