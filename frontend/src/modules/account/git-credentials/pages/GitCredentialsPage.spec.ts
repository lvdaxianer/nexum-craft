import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { setLocale } from '@/i18n'
import GitCredentialsPage from './GitCredentialsPage.vue'
import { useGitCredentialsStore } from '../stores/git-credentials.store'

describe('GitCredentialsPage', () => {
  beforeEach(() => { setLocale('zh'); setActivePinia(createPinia()) })

  it('offers an empty-state action and keeps account credentials local to the page', async () => {
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    expect(wrapper.text()).toContain('还没有 Git 凭据')
    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    expect(wrapper.find('[data-testid="git-credential-form-drawer"]').exists()).toBe(true)
    await wrapper.get('[data-testid="git-credential-prefix"]').setValue('https://git.example.com/')
    await wrapper.get('[data-testid="git-credential-username"]').setValue('alice')
    await wrapper.get('[data-testid="git-credential-form"]').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('创建凭据时必须提供 Token 或 SSH 私钥。')
    wrapper.unmount()
  })

  it('updates only the affected credential when automatic matching is toggled', async () => {
    const store = useGitCredentialsStore()
    store.items = [
      { id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice', enabled: true, secretConfigured: true, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z' },
      { id: 'c2', matchPrefix: 'git@git.example.com:team/', type: 'SSH', username: 'bob', enabled: true, secretConfigured: true, passphraseConfigured: true, updatedAt: '2026-12-25T00:00:00Z' },
    ]
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    const switches = wrapper.findAll('.el-switch')
    await switches[0].trigger('click')
    await flushPromises()
    expect(store.findById('c1')?.enabled).toBe(false)
    expect(store.findById('c2')?.enabled).toBe(true)
  })

  it('replaces the empty state with a retryable failure card when loading fails', async () => {
    const store = useGitCredentialsStore()
    const loadSpy = vi.spyOn(store, 'load')
      .mockRejectedValueOnce(new Error('无权限'))
      .mockResolvedValueOnce([])
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()

    expect(wrapper.find('[data-testid="git-credential-empty"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('凭据列表加载失败')
    expect(wrapper.text()).toContain('无权限')
    expect((wrapper.get('[data-testid="git-credential-add"]').element as HTMLButtonElement).disabled).toBe(true)

    await wrapper.get('[data-testid="git-credential-retry"]').trigger('click')
    await flushPromises()

    expect(loadSpy).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="git-credential-empty"]').exists()).toBe(true)
    wrapper.unmount()
  })
})
