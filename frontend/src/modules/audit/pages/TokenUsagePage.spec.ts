import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { ElSelect } from 'element-plus'
import * as auditApi from '../api'
import TokenUsagePage from './TokenUsagePage.vue'

async function mountPage(path = '/audit/token-usage') {
  mockApiControl.setDelay(0)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/audit/token-usage', component: TokenUsagePage }],
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(TokenUsagePage, {
    global: { plugins: [createPinia(), router] },
  })
  await new Promise((resolve) => window.setTimeout(resolve, 0))
  await flushPromises()
  return { wrapper, router }
}

describe('TokenUsagePage', () => {
  beforeEach(() => resetMockApi())
  afterEach(() => vi.restoreAllMocks())

  it('shows the current user summary and project ranking', async () => {
    const { wrapper } = await mountPage()

    expect(wrapper.get('[data-testid="token-usage-page"] h1').text()).toBe('Token 排行榜')
    expect(wrapper.text()).toContain('当前用户消耗')
    expect(wrapper.text()).toContain('Nexum Craft 平台')
    expect(wrapper.text()).toContain('3,100')
  })

  it('syncs the period filter to the URL', async () => {
    const { wrapper, router } = await mountPage()

    await wrapper.get('[data-period="MONTH"]').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query.period).toBe('MONTH')
    expect(wrapper.get('[data-period="MONTH"]').attributes('aria-pressed')).toBe('true')
  })

  it('renders a retryable error state', async () => {
    vi.spyOn(auditApi, 'getTokenUsage').mockRejectedValue(new Error('Token 统计暂不可用'))

    const { wrapper } = await mountPage()

    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('Token 统计暂不可用'), { timeout: 3000 })
    expect(wrapper.get('[data-testid="token-usage-retry"]')).toBeTruthy()
  })

  it('loads the project filter options only when the selector opens', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const { wrapper } = await mountPage()

    expect(requestSpy.mock.calls.some(([request]) => request.path === '/projects/options')).toBe(false)
    await wrapper.findComponent(ElSelect).vm.$emit('visible-change', true)
    await new Promise((resolve) => window.setTimeout(resolve, 0))
    await flushPromises()

    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects/options')).toHaveLength(1)
  })

  it('keeps token usage available when project options fail and retries locally', async () => {
    mockApiControl.failNext('/projects/options', new ApiError(503, 'OPTIONS_UNAVAILABLE', '项目筛选器暂不可用'))
    const { wrapper } = await mountPage()

    await wrapper.findComponent(ElSelect).vm.$emit('visible-change', true)
    await new Promise((resolve) => window.setTimeout(resolve, 0))
    await flushPromises()

    expect(wrapper.get('[data-testid="token-project-options-error"]').text()).toContain('项目筛选器暂不可用')
    expect(wrapper.text()).toContain('Token 排行榜')
    await wrapper.get('[data-testid="token-project-options-retry"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="token-project-options-error"]').exists()).toBe(false)
  })
})
