import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getSystemNotificationPermission,
  isSystemNotificationEnabled,
  requestSystemNotificationEnable,
  runWithCompletionNotification,
  sendPwaSystemNotification,
  sendSystemNotification,
} from './system-notify'

class MockNotification {
  static permission: NotificationPermission = 'default'
  static requestPermission = vi.fn()
  static instances: MockNotification[] = []

  readonly title: string
  readonly options?: NotificationOptions
  onclick: ((event: Event) => void) | null = null
  readonly close = vi.fn()

  constructor(title: string, options?: NotificationOptions) {
    this.title = title
    this.options = options
    MockNotification.instances.push(this)
  }
}

const STORAGE_KEY = 'nexum.systemNotifyEnabled'
let hasFocusSpy: ReturnType<typeof vi.spyOn>

function setVisibility(state: DocumentVisibilityState): void {
  Object.defineProperty(document, 'visibilityState', { configurable: true, value: state })
}

beforeEach(() => {
  MockNotification.permission = 'default'
  MockNotification.instances = []
  MockNotification.requestPermission = vi.fn(async () => MockNotification.permission)
  Object.defineProperty(window, 'Notification', { configurable: true, value: MockNotification })
  window.localStorage.clear()
  setVisibility('visible')
  hasFocusSpy = vi.spyOn(document, 'hasFocus').mockReturnValue(false)
  vi.spyOn(window, 'focus').mockImplementation(() => {})
})

afterEach(() => {
  vi.restoreAllMocks()
  setVisibility('visible')
  window.localStorage.clear()
})

describe('system-notify', () => {
  it('requests permission and persists enabled flag when granted', async () => {
    MockNotification.permission = 'default'
    MockNotification.requestPermission.mockImplementation(async () => {
      MockNotification.permission = 'granted'
      return 'granted'
    })

    expect(await requestSystemNotificationEnable()).toBe(true)
    expect(MockNotification.requestPermission).toHaveBeenCalledTimes(1)
    expect(isSystemNotificationEnabled()).toBe(true)
    expect(getSystemNotificationPermission()).toBe('granted')
  })

  it('returns false and disables flag when permission is denied', async () => {
    MockNotification.permission = 'denied'
    expect(await requestSystemNotificationEnable()).toBe(false)
    expect(MockNotification.requestPermission).not.toHaveBeenCalled()
    expect(isSystemNotificationEnabled()).toBe(false)
  })

  it('only sends notifications when enabled, granted and window unfocused', () => {
    window.localStorage.setItem(STORAGE_KEY, 'true')
    MockNotification.permission = 'granted'

    hasFocusSpy.mockReturnValue(true)
    expect(sendSystemNotification({ title: '任务完成' })).toBeNull()

    hasFocusSpy.mockReturnValue(false)
    expect(sendSystemNotification({ title: '任务完成' })).not.toBeNull()
    expect(MockNotification.instances).toHaveLength(1)
    expect(MockNotification.instances[0].options).toMatchObject({ icon: '/icon-192.png' })

    MockNotification.permission = 'denied'
    expect(sendSystemNotification({ title: '任务完成' })).toBeNull()

    MockNotification.permission = 'granted'
    window.localStorage.setItem(STORAGE_KEY, 'false')
    expect(sendSystemNotification({ title: '任务完成' })).toBeNull()
  })

  it('focuses window and invokes callback when notification is clicked', () => {
    window.localStorage.setItem(STORAGE_KEY, 'true')
    MockNotification.permission = 'granted'
    const onClick = vi.fn()

    const notification = sendSystemNotification({ title: '任务完成', body: '详情', tag: 't1', onClick })
    notification?.onclick?.(new Event('click'))

    expect(window.focus).toHaveBeenCalledTimes(1)
    expect(onClick).toHaveBeenCalledTimes(1)
    expect(notification?.close).toHaveBeenCalledTimes(1)
  })

  it('runWithCompletionNotification resolves and notifies success while rethrowing errors', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'true')
    MockNotification.permission = 'granted'

    const value = await runWithCompletionNotification(async () => 42, {
      title: '导出报表',
      successBody: (count) => `共 ${count} 条`,
      tag: 'export',
    })
    expect(value).toBe(42)
    expect(MockNotification.instances).toHaveLength(1)
    expect(MockNotification.instances[0].title).toBe('导出报表 已完成')
    expect(MockNotification.instances[0].options).toMatchObject({ body: '共 42 条', tag: 'export' })

    await expect(runWithCompletionNotification(async () => {
      throw new Error('boom')
    }, { title: '导出报表' })).rejects.toThrow('boom')
    expect(MockNotification.instances).toHaveLength(2)
    expect(MockNotification.instances[1].title).toBe('导出报表 失败')
  })
})


describe('sendPwaSystemNotification', () => {
  /**
   * 未开启开关或权限非 granted 时不创建任何通知。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('respects existing notification switch and granted permission', async () => {
    MockNotification.permission = 'granted'
    window.localStorage.setItem(STORAGE_KEY, 'false')
    await expect(sendPwaSystemNotification({ title: '授权确认', tag: 'perm' })).resolves.toBe(false)

    window.localStorage.setItem(STORAGE_KEY, 'true')
    MockNotification.permission = 'denied'
    await expect(sendPwaSystemNotification({ title: '授权确认', tag: 'perm' })).resolves.toBe(false)
    expect(MockNotification.instances).toHaveLength(0)
  })

  /**
   * 优先走页面 Notification，点击时聚焦窗口并触发 onClick 与 close。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('uses page Notification first with working onclick callback and fixed tag', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'true')
    MockNotification.permission = 'granted'
    const onClick = vi.fn()

    const sent = await sendPwaSystemNotification({
      title: '4 项操作待授权确认', body: '涉及会话 A、B', tag: 'nexum-permission-confirmation', onClick,
    })
    expect(sent).toBe(true)
    expect(MockNotification.instances).toHaveLength(1)
    const instance = MockNotification.instances[0]!
    expect(instance.options?.tag).toBe('nexum-permission-confirmation')

    instance.onclick?.(new Event('click'))
    expect(window.focus).toHaveBeenCalled()
    expect(onClick).toHaveBeenCalledTimes(1)
    expect(instance.close).toHaveBeenCalled()
  })

  /**
   * 页面构造器在部分 PWA 环境抛错时回退 Service Worker showNotification。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('falls back to service worker showNotification when page constructor throws', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'true')
    class ThrowingNotification {
      static permission: NotificationPermission = 'granted'
      constructor() { throw new TypeError('Illegal constructor') }
    }
    Object.defineProperty(window, 'Notification', { configurable: true, value: ThrowingNotification })
    const showNotification = vi.fn(async (_title: string, _options?: NotificationOptions) => undefined)
    Object.defineProperty(navigator, 'serviceWorker', {
      configurable: true, value: { ready: Promise.resolve({ showNotification }) },
    })

    await expect(sendPwaSystemNotification({ title: '权限确认', body: 'shell', tag: 'fixed-tag' })).resolves.toBe(true)
    expect(showNotification).toHaveBeenCalledTimes(1)
    expect(showNotification.mock.calls[0]?.[0]).toBe('权限确认')
    expect(showNotification.mock.calls[0]?.[1]).toMatchObject({ tag: 'fixed-tag', body: 'shell' })
  })
})
