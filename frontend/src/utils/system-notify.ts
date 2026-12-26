const SYSTEM_NOTIFY_STORAGE_KEY = 'nexum.systemNotifyEnabled'
const DEFAULT_NOTIFICATION_ICON = '/icon-192.png'

export type SystemNotificationPermission = NotificationPermission | 'unsupported'

export interface SystemNotificationOptions {
  title: string
  body?: string
  tag?: string
  icon?: string
  force?: boolean
  silent?: boolean
  onClick?: () => void
}

export interface PwaSystemNotificationOptions {
  title: string
  body?: string
  tag?: string
  icon?: string
  onClick?: () => void
}

const SERVICE_WORKER_READY_TIMEOUT_MS = 1_000

export interface RunWithNotificationOptions<T> {
  title: string
  successTitle?: string
  successBody?: string | ((result: T) => string | undefined)
  failureTitle?: string
  failureBody?: string | ((error: unknown) => string | undefined)
  tag?: string
  enabled?: boolean | (() => boolean)
}

export function isSystemNotificationSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window
}

export function getSystemNotificationPermission(): SystemNotificationPermission {
  if (!isSystemNotificationSupported()) return 'unsupported'
  return window.Notification.permission
}

export function isSystemNotificationEnabled(): boolean {
  if (typeof window === 'undefined') return false
  try {
    return window.localStorage.getItem(SYSTEM_NOTIFY_STORAGE_KEY) === 'true'
  } catch {
    return false
  }
}

export function setSystemNotificationEnabled(enabled: boolean): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(SYSTEM_NOTIFY_STORAGE_KEY, enabled ? 'true' : 'false')
  } catch {
    // 隐私模式等存储不可写场景忽略持久化失败，仅本次不记录开关。
  }
}

export async function requestSystemNotificationEnable(): Promise<boolean> {
  if (!isSystemNotificationSupported()) return false
  try {
    const permission = window.Notification.permission === 'default'
      ? await window.Notification.requestPermission()
      : window.Notification.permission
    setSystemNotificationEnabled(permission === 'granted')
    return permission === 'granted'
  } catch {
    return false
  }
}

export function isWindowFocused(): boolean {
  if (typeof document === 'undefined') return true
  if (document.visibilityState !== 'visible') return false
  return typeof document.hasFocus === 'function' ? document.hasFocus() : true
}

export function sendSystemNotification(options: SystemNotificationOptions): Notification | null {
  if (!isSystemNotificationSupported() || window.Notification.permission !== 'granted') return null
  if (!options.force && (!isSystemNotificationEnabled() || isWindowFocused())) return null

  let notification: Notification
  try {
    notification = new window.Notification(options.title, {
      body: options.body,
      tag: options.tag,
      icon: options.icon ?? DEFAULT_NOTIFICATION_ICON,
      silent: options.silent,
    })
  } catch {
    return null
  }

  bindNotificationClick(notification, options.onClick)
  return notification
}

/**
 * 发送可由 PWA/浏览器系统通知中心展示的授权提醒通知。
 *
 * 尊重既有系统通知开关与 granted 权限，不受窗口焦点检查限制（是否隐藏由调用调度器判断）。
 * 优先使用页面 Notification 以支持点击直接聚焦窗口并回调；构造器不可用（部分移动端 PWA）时
 * 回退到 Service Worker showNotification。固定 tag 由调用方传入保证系统层面只替换同一张卡片。
 *
 * @param options 通知标题、正文、tag、图标与点击回调
 * @returns 是否成功发出通知
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export async function sendPwaSystemNotification(options: PwaSystemNotificationOptions): Promise<boolean> {
  if (!isSystemNotificationSupported() || window.Notification.permission !== 'granted') return false
  if (!isSystemNotificationEnabled()) return false

  try {
    const notification = new window.Notification(options.title, {
      body: options.body,
      tag: options.tag,
      icon: options.icon ?? DEFAULT_NOTIFICATION_ICON,
    })
    bindNotificationClick(notification, options.onClick)
    return true
  } catch {
    return sendViaServiceWorkerNotification(options)
  }
}

/**
 * 通过 Service Worker registration.showNotification 发送兜底系统通知（带 1 秒 ready 等待上限）。
 *
 * @param options 通知参数
 * @returns 是否成功发送
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function sendViaServiceWorkerNotification(options: PwaSystemNotificationOptions): Promise<boolean> {
  try {
    if (typeof navigator === 'undefined' || !navigator.serviceWorker) return false
    const registration = await resolveServiceWorkerRegistration()
    if (!registration) return false
    await registration.showNotification(options.title, {
      body: options.body,
      tag: options.tag,
      icon: options.icon ?? DEFAULT_NOTIFICATION_ICON,
    })
    return true
  } catch {
    return false
  }
}

/**
 * 有界等待 navigator.serviceWorker.ready，超时返回 undefined 避免永久挂起。
 *
 * @returns ServiceWorkerRegistration 或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function resolveServiceWorkerRegistration(): Promise<ServiceWorkerRegistration | undefined> {
  let timer: ReturnType<typeof setTimeout> | undefined
  try {
    const timeout = new Promise<undefined>((resolve) => {
      timer = setTimeout(() => resolve(undefined), SERVICE_WORKER_READY_TIMEOUT_MS)
    })
    return await Promise.race([navigator.serviceWorker.ready, timeout])
  } finally {
    if (timer !== undefined) clearTimeout(timer)
  }
}

/**
 * 绑定通知点击回调：统一聚焦窗口、执行业务回调并关闭当前通知卡片。
 *
 * @param notification Notification 实例
 * @param onClick 可选点击回调
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function bindNotificationClick(notification: Notification, onClick?: () => void): void {
  notification.onclick = (event: Event) => {
    event.preventDefault()
    window.focus()
    onClick?.()
    notification.close()
  }
}

export async function runWithCompletionNotification<T>(
  task: () => T | Promise<T>,
  options: RunWithNotificationOptions<T>,
): Promise<T> {
  const enabled = typeof options.enabled === 'function' ? options.enabled() : options.enabled !== false
  try {
    const result = await task()
    if (enabled) {
      sendSystemNotification({
        title: options.successTitle ?? `${options.title} 已完成`,
        body: typeof options.successBody === 'function' ? options.successBody(result) : options.successBody,
        tag: options.tag,
      })
    }
    return result
  } catch (error) {
    if (enabled) {
      sendSystemNotification({
        title: options.failureTitle ?? `${options.title} 失败`,
        body: typeof options.failureBody === 'function' ? options.failureBody(error) : options.failureBody,
        tag: options.tag ? `${options.tag}-failed` : undefined,
      })
    }
    throw error
  }
}
