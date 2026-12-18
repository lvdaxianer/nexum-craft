import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { RouterLinkStub } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { resetMockApi } from '@/api/mock-api'
import { useSessionStore } from '../stores/session.store'
import SessionTagRail from './SessionTagRail.vue'

function mountRail(pinia: ReturnType<typeof createPinia>, selectedTagId = '', router?: ReturnType<typeof createRouter>) {
  return mount(SessionTagRail, {
    props: { selectedTagId },
    attachTo: document.body,
    global: { plugins: router ? [pinia, router] : [pinia], stubs: { RouterLink: RouterLinkStub } },
  })
}

describe('SessionTagRail', () => {
  beforeEach(() => {
    resetMockApi()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('renders colored tag dots and emits select with the tag id', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadTags()
    const wrapper = mountRail(pinia)

    const dot = wrapper.get('[data-testid="filter-tag-tag-product"]')
    expect(dot.attributes('aria-pressed')).toBe('false')
    await dot.trigger('click')
    await wrapper.get('[data-testid="filter-all-sessions"]').trigger('click')

    expect(wrapper.emitted('select')).toEqual([['tag-product'], ['']])
  })

  it('creates a tag with a chosen preset color through the dialog', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadTags()
    const create = vi.spyOn(store, 'createTag')
    const wrapper = mountRail(pinia)

    await wrapper.get('[data-testid="create-tag"]').trigger('click')
    const nameInput = wrapper.get('input[placeholder="例如：产品需求"]')
    await nameInput.setValue('产品需求')
    await wrapper.get('[aria-label="选择颜色 #7c3aed"]').trigger('click')
    await wrapper.get('[data-testid="save-tag"]').trigger('click')

    await vi.waitFor(() => expect(create).toHaveBeenCalledWith({ name: '产品需求', color: '#7c3aed' }))
    await vi.waitFor(() => expect(store.tags.some((tag) => tag.name === '产品需求' && tag.color === '#7c3aed')).toBe(true))
  })

  it('keeps the dialog open with an inline error and preserves input when saving fails', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadTags()
    vi.spyOn(store, 'createTag').mockRejectedValue(new Error('标签名称已存在'))
    const wrapper = mountRail(pinia)

    await wrapper.get('[data-testid="create-tag"]').trigger('click')
    const nameInput = wrapper.get('input[placeholder="例如：产品需求"]')
    await nameInput.setValue('重复标签')
    await wrapper.get('[data-testid="save-tag"]').trigger('click')

    await vi.waitFor(() => expect(wrapper.get('.tag-editor [role="alert"]').text()).toContain('标签名称已存在'))
    expect((nameInput.element as HTMLInputElement).value).toBe('重复标签')
  })

  it('opens edit actions from a tag dot and updates its color', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadTags()
    const update = vi.spyOn(store, 'updateTag')
    const wrapper = mountRail(pinia, 'tag-product')

    await wrapper.get('[data-testid="filter-tag-tag-product"]').trigger('focus')
    const editButton = document.body.querySelector<HTMLButtonElement>('[data-testid="edit-tag-tag-product"]')
    expect(editButton).not.toBeNull()
    editButton?.click()
    await wrapper.vm.$nextTick()

    await wrapper.get('[aria-label="选择颜色 #2f6fde"]').trigger('click')
    await wrapper.get('[data-testid="save-tag"]').trigger('click')

    await vi.waitFor(() => expect(update).toHaveBeenCalledWith('tag-product', { name: '产品', color: '#2f6fde' }))
  })

  it('shows a back link to active sessions from the archive route', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/sessions/archive', name: 'session-archive', component: { template: '<div />' } }],
    })
    await router.push('/sessions/archive')
    await router.isReady()
    const wrapper = mountRail(createPinia(), '', router)

    expect(wrapper.get('[data-testid="back-to-active-sessions"]').text()).toContain('会话')
  })
})
