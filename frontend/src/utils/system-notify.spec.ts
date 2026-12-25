import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getSystemNotificationPermission,
  isSystemNotificationEnabled,
  requestSystemNotificationEnable,
  runWithCompletionNotification,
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
