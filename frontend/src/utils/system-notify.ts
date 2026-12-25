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

  notification.onclick = (event: Event) => {
    event.preventDefault()
    window.focus()
    options.onClick?.()
    notification.close()
  }
  return notification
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
