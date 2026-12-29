import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent } from 'vue'
import { PAGE_RELOAD_DELAY_MS, usePageReloadScheduler } from './use-page-reload'

describe('usePageReloadScheduler', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  function mountScheduler(reload: () => void) {
    let api!: ReturnType<typeof usePageReloadScheduler>
    const wrapper = mount(defineComponent({
      setup() {
        api = usePageReloadScheduler(reload, PAGE_RELOAD_DELAY_MS)
        return () => null
      },
    }))
    return { wrapper, api }
  }

  it('reloads after the delay and rescheduling replaces the previous timer', () => {
    const reload = vi.fn()
    const { api } = mountScheduler(reload)

    api.scheduleReload()
    vi.advanceTimersByTime(PAGE_RELOAD_DELAY_MS - 200)
    api.scheduleReload()
    vi.advanceTimersByTime(PAGE_RELOAD_DELAY_MS - 1)
    expect(reload).not.toHaveBeenCalled()

    vi.advanceTimersByTime(1)
    expect(reload).toHaveBeenCalledOnce()
  })

  it('does not reload after cancellation or unmount', () => {
    const reload = vi.fn()
    const { wrapper, api } = mountScheduler(reload)

    api.scheduleReload()
    api.cancelScheduledReload()
    vi.advanceTimersByTime(PAGE_RELOAD_DELAY_MS * 2)
    expect(reload).not.toHaveBeenCalled()

    api.scheduleReload()
    wrapper.unmount()
    vi.advanceTimersByTime(PAGE_RELOAD_DELAY_MS * 2)
    expect(reload).not.toHaveBeenCalled()
  })
})
