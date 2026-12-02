import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import AuditLogPage from './AuditLogPage.vue'

describe('AuditLogPage', () => {
  it('shows paginated audit entries and opens an entry detail', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/audit', component: AuditLogPage }],
    })
    await router.push('/audit')
    await router.isReady()

    const wrapper = mount(AuditLogPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('审计记录')
    expect(wrapper.text()).toContain('林墨')
    expect(wrapper.text()).toContain('第 1 页')

    await wrapper.get('[data-audit-id="audit-001"]').trigger('click')
    expect(wrapper.text()).toContain('操作详情')
    expect(wrapper.text()).toContain('创建工作区')
  })
})
