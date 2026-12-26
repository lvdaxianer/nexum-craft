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

  it('validates the required secret at field level before submit', async () => {
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    await wrapper.get('[data-testid="git-credential-prefix"]').setValue('https://git.example.com/')
    await wrapper.get('[data-testid="git-credential-username"]').setValue('alice')
    await wrapper.get('input[type="password"]').trigger('blur')
    await flushPromises()

    expect(wrapper.get('.secret-form-item').classes()).toContain('is-error')
    wrapper.unmount()
  })

  it('shows optional commit identity overrides and explains user-management fallback', async () => {
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()

    expect(wrapper.text()).toContain('Git 提交人身份')
    expect(wrapper.text()).toContain('未填写覆盖值时使用用户管理资料')
    const inputs = wrapper.findAll('.identity-card input')
    await inputs[0].setValue('Alice Dev')
    await inputs[1].setValue('dev@example.com')
    await wrapper.find('.identity-card .el-button--primary').trigger('click')
    await flushPromises()

    const store = useGitCredentialsStore()
    expect(store.identity?.gitName).toBe('Alice Dev')
    expect(store.identity?.gitEmail).toBe('dev@example.com')
    wrapper.unmount()
  })

  it('keeps commit identity inputs disabled while loading and editable afterwards', async () => {
    const store = useGitCredentialsStore()
    let resolveIdentity!: (value: Awaited<ReturnType<typeof store.loadIdentity>>) => void
    vi.spyOn(store, 'loadIdentity').mockReturnValue(new Promise((resolve) => { resolveIdentity = resolve }))
    store.identityLoading = true

    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    expect((wrapper.findAll('.identity-card input')[0].element as HTMLInputElement).disabled).toBe(true)

    resolveIdentity({
      gitName: '', gitEmail: '', userDisplayName: '当前用户', userEmail: 'user@example.com',
      resolvedName: '当前用户', resolvedEmail: 'user@example.com',
    })
    store.identityLoading = false
    await flushPromises()

    const nameInput = wrapper.findAll('.identity-card input')[0]
    expect((nameInput.element as HTMLInputElement).disabled).toBe(false)
    await nameInput.setValue('Alice Dev')
    expect((nameInput.element as HTMLInputElement).value).toBe('Alice Dev')
    wrapper.unmount()
  })

  it('keeps the Git prefix format example visible after the user starts typing', async () => {
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    const hint = wrapper.get('[data-testid="git-credential-prefix-hint"]')

    expect(hint.text()).toContain('https://git.example.com/')
    await wrapper.get('[data-testid="git-credential-prefix"]').setValue('https://git.example.com')
    expect(hint.text()).toContain('https://git.example.com/team-a/')
    wrapper.unmount()
  })

  it('shows a field-level explanation when the server rejects the Git prefix', async () => {
    const store = useGitCredentialsStore()
    vi.spyOn(store, 'create').mockRejectedValue(Object.assign(new Error('Git 凭据参数无效'), {
      code: 'GIT_CREDENTIAL_INVALID',
      details: { field: 'matchPrefix' },
    }))
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    await wrapper.get('[data-testid="git-credential-prefix"]').setValue('https://git.example.com')
    await wrapper.get('[data-testid="git-credential-username"]').setValue('alice')
    await wrapper.get('[data-testid="git-credential-secret"]').setValue('token')
    await wrapper.get('[data-testid="git-credential-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.get('[data-testid="git-credential-prefix-error"]').text()).toContain('地址前缀')
    expect(wrapper.get('[data-testid="git-credential-prefix-error"]').text()).toContain('https://git.example.com/')
    expect(wrapper.get('.prefix-input').classes()).toContain('is-invalid')
    wrapper.unmount()
  })

  it('closes the form drawer after a successful save and resets its fields', async () => {
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-prefix"]').setValue('https://git.example.com/team-a/')
    await wrapper.get('[data-testid="git-credential-username"]').setValue('alice')
    const secretInput = wrapper.findAllComponents({ name: 'ElInput' }).find((input) => input.props('type') === 'password')!
    await secretInput.setValue('ghp_token')
    await wrapper.get('[data-testid="git-credential-form"]').trigger('submit')
    await flushPromises()

    const store = useGitCredentialsStore()
    expect(store.items).toHaveLength(1)
    expect(wrapper.find('[data-testid="git-credential-form-drawer"]').exists()).toBe(false)

    await wrapper.get('[data-testid="git-credential-add"]').trigger('click')
    await flushPromises()
    expect((wrapper.get('[data-testid="git-credential-prefix"]').element as HTMLInputElement).value).toBe('')
    wrapper.unmount()
  })

  it('clears secret and passphrase when switching connection types so hidden fields never block submit', async () => {
    const store = useGitCredentialsStore()
    store.items = [{
      id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice',
      enabled: true, secretConfigured: true, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z',
    }]
    const wrapper = mount(GitCredentialsPage, { global: { stubs: { teleport: true } } })
    await flushPromises()
    await wrapper.findAll('button').find((button) => button.text().includes('编辑'))!.trigger('click')
    await flushPromises()

    await wrapper.findAll('input[type="radio"]')[1].setValue('SSH')
    await flushPromises()
    await wrapper.findAll('input[type="password"]')[0].setValue('ssh-passphrase')
    await wrapper.findAll('input[type="radio"]')[0].setValue('HTTPS')
    await flushPromises()

    await wrapper.findAll('input[type="password"]')[0].setValue('ghp_replacement')
    await wrapper.get('[data-testid="git-credential-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).not.toContain('Passphrase 仅适用于 SSH 连接方式。')
    expect(store.findById('c1')?.type).toBe('HTTPS')
    expect(store.findById('c1')?.passphraseConfigured).toBe(false)
    expect(wrapper.find('[data-testid="git-credential-form-drawer"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('closes the delete confirmation popover and clears state after deleting', async () => {
    const store = useGitCredentialsStore()
    store.items = [{
      id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice',
      enabled: true, secretConfigured: true, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z',
    }]
    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    await wrapper.get('[data-testid="git-credential-delete"]').trigger('click')
    await flushPromises()
    const confirmButton = wrapper.find('[data-testid="action-confirm-submit"]')
    expect(confirmButton.exists()).toBe(true)
    await confirmButton.trigger('click')
    await flushPromises()

    expect(store.items).toHaveLength(0)
    expect(wrapper.find('[data-testid="action-confirm-submit"]').exists()).toBe(false)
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

  it('copies a configured secret once and disables the action while pending', async () => {
    const store = useGitCredentialsStore()
    store.items = [
      { id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice', enabled: true, secretConfigured: true, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z' },
    ]
    let resolveCopy!: (value: string) => void
    const copySecret = vi.spyOn(store, 'copySecret').mockReturnValue(new Promise((resolve) => { resolveCopy = resolve }))
    const writeText = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText } })

    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    const copyButton = wrapper.get('[data-testid="git-credential-copy"]')

    await copyButton.trigger('click')
    expect(copySecret).toHaveBeenCalledTimes(1)
    expect((copyButton.element as HTMLButtonElement).disabled).toBe(true)

    await copyButton.trigger('click')
    expect(copySecret).toHaveBeenCalledTimes(1)

    resolveCopy('token-value')
    await flushPromises()
    expect(writeText).toHaveBeenCalledWith('token-value')
    expect((copyButton.element as HTMLButtonElement).disabled).toBe(false)

    await wrapper.findAll('.credential-buttons .el-button')[1].trigger('click')
    expect(wrapper.find('[data-testid="git-credential-form-copy"]').exists()).toBe(true)
    wrapper.unmount()
  })

  it('does not offer copy for a credential without a configured secret', async () => {
    const store = useGitCredentialsStore()
    store.items = [
      { id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice', enabled: true, secretConfigured: false, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z' },
    ]

    const wrapper = mount(GitCredentialsPage)
    await flushPromises()

    expect(wrapper.find('[data-testid="git-credential-copy"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('keeps the copy action retryable when the clipboard rejects the write', async () => {
    const store = useGitCredentialsStore()
    store.items = [
      { id: 'c1', matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice', enabled: true, secretConfigured: true, passphraseConfigured: false, updatedAt: '2026-12-25T00:00:00Z' },
    ]
    vi.spyOn(store, 'copySecret').mockResolvedValue('token-value')
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: vi.fn().mockRejectedValue(new Error('clipboard denied')) } })

    const wrapper = mount(GitCredentialsPage)
    await flushPromises()
    const copyButton = wrapper.get('[data-testid="git-credential-copy"]')

    await copyButton.trigger('click')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('clipboard denied')
    expect((copyButton.element as HTMLButtonElement).disabled).toBe(false)
    wrapper.unmount()
  })
})
