import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { setLocale } from '@/i18n'
import HeaderTipsFlip from './HeaderTipsFlip.vue'

describe('HeaderTipsFlip', () => {
  beforeEach(() => {
    setLocale('zh')
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('auto-rolls tips every 2 seconds without manual controls', async () => {
    const wrapper = mount(HeaderTipsFlip)
    const text = () => wrapper.get('[data-testid="header-tip-text"]').text()
    expect(wrapper.find('[data-testid="header-tip-prev"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="header-tip-next"]').exists()).toBe(false)

    const firstTip = text()
    expect(firstTip).toContain('Skill')

    vi.advanceTimersByTime(1999)
    await wrapper.vm.$nextTick()
    expect(text()).toBe(firstTip)

    vi.advanceTimersByTime(1)
    await wrapper.vm.$nextTick()
    expect(text()).toContain('Plan')

    vi.advanceTimersByTime(2000)
    await wrapper.vm.$nextTick()
    expect(text()).toContain('目标模式')
    wrapper.unmount()
  })

  it('pauses auto-scroll while hovered and resumes on mouseleave', async () => {
    const wrapper = mount(HeaderTipsFlip)
    const text = () => wrapper.get('[data-testid="header-tip-text"]').text()

    await wrapper.get('[data-testid="header-tips-flip"]').trigger('mouseenter')
    vi.advanceTimersByTime(10_000)
    await wrapper.vm.$nextTick()
    expect(text()).toContain('Skill')

    await wrapper.get('[data-testid="header-tips-flip"]').trigger('mouseleave')
    vi.advanceTimersByTime(2000)
    await wrapper.vm.$nextTick()
    expect(text()).toContain('Plan')
    wrapper.unmount()
  })

  it('updates displayed tips when interface locale changes and cleans timer on unmount', async () => {
    const wrapper = mount(HeaderTipsFlip)
    setLocale('en')
    await wrapper.vm.$nextTick()
    expect(wrapper.text()).toContain('Tip')
    expect(wrapper.get('[data-testid="header-tip-text"]').text()).toContain('Skill')
    wrapper.unmount()
    expect(vi.getTimerCount()).toBe(0)
  })
})
