import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import GlobalLoadingIndicator from './GlobalLoadingIndicator.vue'
import { beginGlobalLoading } from './global-loading'

describe('GlobalLoadingIndicator', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    document.body.innerHTML = ''
  })

  afterEach(() => {
    vi.useRealTimers()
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
