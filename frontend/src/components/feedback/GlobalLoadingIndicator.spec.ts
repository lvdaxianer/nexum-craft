import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import GlobalLoadingIndicator from './GlobalLoadingIndicator.vue'
import { beginGlobalLoading, withGlobalLoading } from './global-loading'

describe('GlobalLoadingIndicator', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    document.body.innerHTML = ''
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('shares one fullscreen mask across concurrent callers and supports custom text', async () => {
    const wrapper = mount(GlobalLoadingIndicator)
    const stopApi = beginGlobalLoading()
    let finishTask!: () => void
    const taskPromise = withGlobalLoading(
      () => new Promise<void>((resolve) => { finishTask = resolve }),
      '导出中…',
    )

    await vi.advanceTimersByTimeAsync(200)
    await nextTick()

    const masks = document.body.querySelectorAll('.el-loading-mask.is-fullscreen')
    expect(masks.length).toBe(1)
    expect(masks[0].textContent).toContain('导出中…')

    stopApi()
    await vi.advanceTimersByTimeAsync(150)
    await nextTick()
    expect(document.body.querySelector('.el-loading-mask.is-fullscreen')).not.toBeNull()

    finishTask()
    await taskPromise
    await vi.advanceTimersByTimeAsync(150)
    await nextTick()
    await vi.runAllTimersAsync()
    await nextTick()

    expect(document.body.querySelector('.el-loading-mask.is-fullscreen')).toBeNull()
    wrapper.unmount()
  })

  it('shows Element Plus fullscreen loading instead of top banner and closes when requests finish', async () => {
    const wrapper = mount(GlobalLoadingIndicator)
    const stop = beginGlobalLoading()

    await vi.advanceTimersByTimeAsync(200)
    await nextTick()

    expect(document.body.querySelector('.el-loading-mask.is-fullscreen')).not.toBeNull()
    expect(document.querySelector('.global-loading')).toBeNull()

    stop()
    await vi.advanceTimersByTimeAsync(150)
    await nextTick()
    await vi.runAllTimersAsync()
    await nextTick()

    expect(document.body.querySelector('.el-loading-mask.is-fullscreen')).toBeNull()
    wrapper.unmount()
  })
})
