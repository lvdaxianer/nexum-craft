import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import WorkspaceSyncStatusPanel from './WorkspaceSyncStatusPanel.vue'

describe('WorkspaceSyncStatusPanel', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  afterEach(() => {
    vi.useRealTimers()
    Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true })
  })

  function mountPanel() {
    return mount(WorkspaceSyncStatusPanel, {
      props: { workspaceId: 'workspace-main' },
      global: { stubs: { RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' } } },
    })
  }

  async function waitForInitialLoad() {
    const wrapper = mountPanel()
    await new Promise((resolve) => window.setTimeout(resolve, 50))
    expect(wrapper.find('[data-testid="sync-status-list"]').exists()).toBe(true)
    return wrapper
  }

  it('renders both managed scopes and keeps failed status visible with retry', async () => {
    const wrapper = await waitForInitialLoad()

    expect(wrapper.get('[data-testid="sync-status-references"]').text()).toContain('已同步')
    expect(wrapper.get('[data-testid="sync-status-artifacts"]').text()).toContain('同步失败')
    expect(wrapper.get('[data-testid="sync-retry-artifacts"]').text()).toContain('重试')
    expect(wrapper.get('[data-testid="workspace-version-entry"]').element.tagName).toBe('BUTTON')
    expect(wrapper.text()).toContain('内容已持久化到独立存储')
    wrapper.unmount()
  })

  it('requests the version drawer without navigating away', async () => {
    const wrapper = await waitForInitialLoad()

    await wrapper.get('[data-testid="workspace-version-entry"]').trigger('click')

    expect(wrapper.emitted('openVersions')).toHaveLength(1)
    expect(wrapper.get('[data-testid="workspace-version-entry"]').element.tagName).toBe('BUTTON')
    wrapper.unmount()
  })

  it('keeps the current list mounted while a refresh is pending', async () => {
    const wrapper = await waitForInitialLoad()
    const listElement = wrapper.get('[data-testid="sync-status-list"]').element
    vi.useFakeTimers()
    mockApiControl.setDelay(1000)

    await wrapper.get('[data-testid="sync-status-refresh"]').trigger('click')

    expect(wrapper.get('[data-testid="sync-status-list"]').element).toBe(listElement)
    expect(wrapper.find('[data-testid="sync-status-loading"]').exists()).toBe(false)

    vi.advanceTimersByTime(1000)
    await vi.waitFor(() => expect(wrapper.get('[data-testid="sync-status-refresh"]').attributes('disabled')).toBeUndefined())
    wrapper.unmount()
  })

  it('retries only the failed scope and merges the successful status', async () => {
    const wrapper = await waitForInitialLoad()
    vi.useFakeTimers()
    mockApiControl.setDelay(1000)

    const retryButton = wrapper.get('[data-testid="sync-retry-artifacts"]')
    await retryButton.trigger('click')
    expect(retryButton.attributes('disabled')).toBeDefined()

    vi.advanceTimersByTime(1000)
    await vi.waitFor(() => expect(wrapper.get('[data-testid="sync-status-artifacts"]').text()).toContain('已同步'))
    expect(wrapper.get('[data-testid="sync-status-artifacts"]').text()).not.toContain('同步失败')
    wrapper.unmount()
  })

  it('pauses polling while hidden and refreshes immediately when visible again', async () => {
    vi.useFakeTimers()
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mountPanel()
    await vi.advanceTimersByTimeAsync(1)
    const initialCount = requestSpy.mock.calls.filter(([request]) => request.path.endsWith('/sync-status')).length

    Object.defineProperty(document, 'visibilityState', { value: 'hidden', configurable: true })
    document.dispatchEvent(new Event('visibilitychange'))
    await vi.advanceTimersByTimeAsync(10_000)
    const hiddenCount = requestSpy.mock.calls.filter(([request]) => request.path.endsWith('/sync-status')).length
    expect(hiddenCount).toBe(initialCount)

    Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true })
    document.dispatchEvent(new Event('visibilitychange'))
    await vi.advanceTimersByTimeAsync(1)
    const visibleCount = requestSpy.mock.calls.filter(([request]) => request.path.endsWith('/sync-status')).length
    expect(visibleCount).toBeGreaterThan(hiddenCount)
    wrapper.unmount()
  })
})
