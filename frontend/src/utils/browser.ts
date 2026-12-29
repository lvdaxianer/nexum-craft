/**
 * 刷新当前浏览器页面，使已同步的运行时资源在重新加载后生效。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function reloadCurrentPage(): void {
  window.location.reload()
}
