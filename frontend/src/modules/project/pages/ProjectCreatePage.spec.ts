import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { flushPromises } from '@vue/test-utils'
import { ElOption, ElSelect } from 'element-plus'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import * as projectApi from '../api'
import ProjectCreatePage from './ProjectCreatePage.vue'
import * as templateApi from '../template-api'

describe('ProjectCreatePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  afterEach(() => vi.restoreAllMocks())

  it('switches project source fields by project type', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.text()).toContain('Git 仓库列表')

    await wrapper.get('button[data-type="folder"]').trigger('click')

    expect(wrapper.text()).not.toContain('远程 Git 仓库地址')
    expect(wrapper.text()).toContain('项目目录名称')
  })

  it('shows an initial branch only for Git projects and submits it', async () => {
    const provision = vi.spyOn(projectApi, 'provisionProjectRequest').mockResolvedValue({
      provisioningId: 'provision-branch', projectId: 'project-branch', workspaceId: 'workspace-branch', sessionId: 'session-branch', status: 'READY',
      checkpoint: 'SESSION_BOUND', sessionRoute: '/projects/project-branch/workspaces/workspace-branch/session', workspacePath: '/workspace/project-branch', retryable: false,
    })
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })

    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    const branchInput = wrapper.get('[data-testid="project-branch-input"]')
    expect((branchInput.element as HTMLInputElement).value).toBe('main')
    await branchInput.setValue('develop')
    await wrapper.get('button[data-type="folder"]').trigger('click')
    expect(wrapper.find('[data-testid="project-branch-input"]').exists()).toBe(false)
    await wrapper.get('button[data-type="git"]').trigger('click')
    await wrapper.get('[data-testid="project-branch-input"]').setValue('develop')
    await wrapper.get('[data-testid="project-name-input"]').setValue('分支项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('https://git.example.com/team/app.git')
    const [textSelect, multimodalSelect] = wrapper.findAllComponents(ElSelect)
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()
    await wrapper.get('form.create-layout').trigger('submit')
    await flushPromises()

    expect(provision).toHaveBeenCalledWith(expect.objectContaining({ type: 'git', branch: 'develop' }))
  })

  it('treats project context as optional and submits it when provided', async () => {
    const provision = vi.spyOn(projectApi, 'provisionProjectRequest').mockResolvedValue({
      provisioningId: 'provision-context', projectId: 'project-context', workspaceId: 'workspace-context', sessionId: 'session-context', status: 'READY',
      checkpoint: 'SESSION_BOUND', sessionRoute: '/projects/project-context/workspaces/workspace-context/session', workspacePath: '/workspace/project-context', retryable: false,
    })
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })

    const wrapper = mount(ProjectCreatePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    expect(wrapper.find('[data-testid="project-context-input"]').exists()).toBe(true)
    await wrapper.get('[data-testid="project-name-input"]').setValue('带上下文项目')
    await wrapper.get('[data-testid="project-context-input"]').setValue('只允许修改当前工作区源码')
    await wrapper.get('[data-testid="project-source-input"]').setValue('https://git.example.com/team/app.git')
    const [textSelect, multimodalSelect] = wrapper.findAllComponents(ElSelect)
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    await wrapper.get('form.create-layout').trigger('submit')
    await flushPromises()

    expect(provision).toHaveBeenCalledWith(expect.objectContaining({ context: '只允许修改当前工作区源码' }))
  })

  it('adds and removes Git repositories while showing their workspace directories', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.findAll('[data-testid^="project-repository-row-"]')).toHaveLength(1)
    await wrapper.get('[data-testid="add-git-repository"]').trigger('click')

    expect(wrapper.findAll('[data-testid^="project-repository-row-"]')).toHaveLength(2)
    expect(wrapper.text()).toContain('git/未命名仓库/')

    const secondSource = wrapper.findAll('[data-repository-field="source"]')[1]
    await secondSource.setValue('https://git.example.com/team/backend.git')
    expect(wrapper.text()).toContain('git/backend/')

    await wrapper.findAll('[data-testid="remove-git-repository"]')[1].trigger('click')
    expect(wrapper.findAll('[data-testid^="project-repository-row-"]')).toHaveLength(1)
  })

  it('submits ordered repository payload and preserves input after a provisioning failure', async () => {
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })
    const provision = vi.spyOn(projectApi, 'provisionProjectRequest').mockRejectedValue(new ApiError(400, 'PROJECT_REPOSITORY_CONFLICT', '仓库目录重复'))
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('[data-testid="project-name-input"]').setValue('多仓库项目')
    await wrapper.get('[data-repository-field="source"]').setValue('https://git.example.com/team/frontend.git')
    await wrapper.get('[data-repository-field="branch"]').setValue('main')
    await wrapper.get('[data-repository-field="purpose"]').setValue('前端应用')
    await wrapper.get('[data-testid="add-git-repository"]').trigger('click')
    const sources = wrapper.findAll('[data-repository-field="source"]')
    const branches = wrapper.findAll('[data-repository-field="branch"]')
    const purposes = wrapper.findAll('[data-testid="project-repository-purpose"]')
    await sources[1].setValue('https://git.example.com/team/backend.git')
    await branches[1].setValue('develop')
    await purposes[1].setValue('后端服务')
    const [textSelect, multimodalSelect] = wrapper.findAllComponents(ElSelect)
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    await wrapper.get('form.create-layout').trigger('submit')
    await flushPromises()

    expect(provision).toHaveBeenCalledWith(expect.objectContaining({
      source: 'https://git.example.com/team/frontend.git',
      branch: 'main',
      repositories: [
        { source: 'https://git.example.com/team/frontend.git', branch: 'main', purpose: '前端应用' },
        { source: 'https://git.example.com/team/backend.git', branch: 'develop', purpose: '后端服务' },
      ],
    }))
    expect(wrapper.text()).toContain('仓库目录重复')
    expect((wrapper.get('[data-repository-field="source"]').element as HTMLInputElement).value).toBe('https://git.example.com/team/frontend.git')
    expect(wrapper.findAll('[data-repository-field="source"]')).toHaveLength(2)
  })

  it('switches to a reference-only QA project and keeps the first-session action', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('button[data-scenario="qa"]').trigger('click')

    expect(wrapper.text()).toContain('问答项目只需要参考资料')
    expect(wrapper.text()).not.toContain('远程 Git 仓库地址')
    expect(wrapper.get('[data-testid="project-submit"]').text()).toContain('创建项目并进入会话')
  })

  it('loads enabled models and requires both model types', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    const [textSelect, multimodalSelect] = wrapper.findAllComponents(ElSelect)
    const optionLabels = (select: (typeof textSelect)) => select.findAllComponents(ElOption).map((option) => option.props('label')).join(' ')

    await vi.waitFor(() => expect(optionLabels(textSelect)).toContain('Nexum Code Pro'))

    expect(optionLabels(multimodalSelect)).toContain('本地快速模型')
    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeDefined()

    await wrapper.get('[data-testid="project-name-input"]').setValue('双模型项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('空白目录')
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeUndefined()
  })

  it('keeps entered project data visible when model loading fails', async () => {
    mockApiControl.failNext('/models', new ApiError(503, 'MODEL_UNAVAILABLE', '模型服务暂不可用'))
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('input').setValue('保留输入的项目')
    await vi.waitFor(() => expect(wrapper.text()).toContain('模型服务暂不可用'))

    expect(wrapper.get('input').element.value).toBe('保留输入的项目')
    expect(wrapper.text()).toContain('模型服务暂不可用')
  })

  it('keeps project input visible when capability options fail and recover through retry', async () => {
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest')
      .mockRejectedValueOnce(new ApiError(403, 'FORBIDDEN', '无权限'))
      .mockResolvedValueOnce([])
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([])

    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('[data-testid="project-name-input"]').setValue('保留输入的项目')
    await wrapper.get('button[data-scenario="custom"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="capability-options-error"]').exists()).toBe(true))

    expect(wrapper.get('[data-testid="project-name-input"]').element).toHaveProperty('value', '保留输入的项目')
    expect(wrapper.get('[data-testid="capability-options-error"]').text()).not.toContain('无权限')

    await wrapper.get('[data-testid="capability-options-retry"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="capability-options-error"]').exists()).toBe(false))
    expect(wrapper.get('[data-testid="project-name-input"]').element).toHaveProperty('value', '保留输入的项目')
  })

  it('loads template capabilities and submits CUSTOM composition fields', async () => {
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })
    const provision = vi.spyOn(projectApi, 'provisionProjectRequest').mockResolvedValue({
      provisioningId: 'provision-1', projectId: 'project-1', workspaceId: 'workspace-1', sessionId: 'session-1', status: 'READY',
      checkpoint: 'SESSION_BOUND', sessionRoute: '/projects/project-1/workspaces/workspace-1/session', workspacePath: '/workspace/project-1', retryable: false,
    })
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest').mockResolvedValue([{
      id: 'template-1', name: '交付模板', icon: '🚀', description: '标准交付', promptId: 'prompt-1', promptVersion: 1,
      promptSnapshot: '你是一名交付助手。', skills: [{ id: 'skill-1', name: 'Git 助手', version: 2 }],
      reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1, available: true, publishedVersion: 1,
    }])
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([{ id: 'prompt-2', name: '自定义 Prompt', description: '', tags: [], content: '自定义', version: 1, reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([{ id: 'skill-2', name: '自定义 Skill', description: '', tags: [], version: 1, fileSize: 1, originalFilename: 'skill.zip', reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }])

    const wrapper = mount(ProjectCreatePage, { global: { plugins: [createPinia()], stubs: { RouterLink: true } } })
    await wrapper.get('button[data-scenario="custom"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="project-capability-picker"]').exists()).toBe(true))
    expect(templateApi.listScenarioTemplateOptionsRequest).toHaveBeenCalled()
    const capabilityPicker = wrapper.get('[data-testid="project-capability-picker"]')
    const [templateSelect] = capabilityPicker.findAllComponents(ElSelect)
    templateSelect.vm.$emit('update:modelValue', 'template-1')
    await wrapper.vm.$nextTick()
    expect(capabilityPicker.find('[data-testid="project-prompt-select"]').exists()).toBe(false)
    expect(capabilityPicker.find('[data-testid="project-skill-select"]').exists()).toBe(false)
    expect(capabilityPicker.text()).toContain('已绑定场景模板 v1')
    await wrapper.get('[data-testid="project-name-input"]').setValue('自定义项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('custom-source')
    const textSelect = wrapper.findAllComponents(ElSelect).find((select) => select.attributes('data-testid') === 'text-model-select')
    const multimodalSelect = wrapper.findAllComponents(ElSelect).find((select) => select.attributes('data-testid') === 'multimodal-model-select')
    if (!textSelect || !multimodalSelect) throw new Error('模型选择器未渲染')
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()
    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeUndefined()
    await wrapper.get('form.create-layout').trigger('submit')
    await flushPromises()

    expect(provision).toHaveBeenCalledWith(expect.objectContaining({ scenario: 'custom', templateId: 'template-1', templateVersion: 1, promptId: undefined, skillIds: undefined }))
  })

  it('keeps scenario template and manual Prompt/Skill selection mutually exclusive', async () => {
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest').mockResolvedValue([{
      id: 'template-1', name: '交付模板', icon: '🚀', description: '标准交付', promptId: 'prompt-1', promptVersion: 1,
      promptSnapshot: '你是一名交付助手。', skills: [{ id: 'skill-1', name: 'Git 助手', version: 2 }],
      reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1, available: true, publishedVersion: 1,
    }])
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([{ id: 'prompt-2', name: '自定义 Prompt', description: '', tags: [], content: '自定义', version: 1, reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([{ id: 'skill-2', name: '自定义 Skill', description: '', tags: [], version: 1, fileSize: 1, originalFilename: 'skill.zip', reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }])

    const wrapper = mount(ProjectCreatePage, { global: { plugins: [createPinia()], stubs: { RouterLink: true } } })
    await wrapper.get('button[data-scenario="custom"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="project-capability-picker"]').exists()).toBe(true))
    const picker = wrapper.get('[data-testid="project-capability-picker"]')

    expect(picker.find('[data-testid="project-template-select"]').exists()).toBe(true)
    expect(picker.find('[data-testid="project-prompt-select"]').exists()).toBe(false)

    await picker.get('[data-testid="capability-mode-custom"]').trigger('click')
    await wrapper.vm.$nextTick()
    expect(picker.find('[data-testid="project-template-select"]').exists()).toBe(false)
    expect(picker.find('[data-testid="project-prompt-select"]').exists()).toBe(true)
    expect(picker.find('[data-testid="project-skill-select"]').exists()).toBe(true)

    const manualPrompt = picker.findAllComponents(ElSelect).find((select: { attributes: (key: string) => string }) => select.attributes('data-testid') === 'project-prompt-select')
    if (!manualPrompt) throw new Error('自定义 Prompt 选择器未渲染')
    manualPrompt.vm.$emit('update:modelValue', 'prompt-2')
    await wrapper.vm.$nextTick()
    await picker.get('[data-testid="capability-mode-template"]').trigger('click')
    await wrapper.vm.$nextTick()

    const templateSelect = picker.findAllComponents(ElSelect).find((select: { attributes: (key: string) => string }) => select.attributes('data-testid') === 'project-template-select')
    if (!templateSelect) throw new Error('场景模板选择器未渲染')
    expect(templateSelect.props('modelValue')).toBe('')
    templateSelect.vm.$emit('update:modelValue', 'template-1')
    await wrapper.vm.$nextTick()
    expect(picker.find('[data-testid="project-prompt-select"]').exists()).toBe(false)
    expect(picker.get('[data-testid="project-template-bound-summary"]').text()).toContain('Git 助手')
  })

  it('allows a custom Git project to submit without selecting a Prompt', async () => {
    const provision = vi.spyOn(projectApi, 'provisionProjectRequest').mockResolvedValue({
      provisioningId: 'provision-no-prompt', projectId: 'project-no-prompt', workspaceId: 'workspace-no-prompt', sessionId: 'session-no-prompt', status: 'READY',
      checkpoint: 'SESSION_BOUND', sessionRoute: '/projects/project-no-prompt/workspaces/workspace-no-prompt/session', workspacePath: '/workspace/project-no-prompt', retryable: false,
    })
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([])

    const wrapper = mount(ProjectCreatePage, { global: { plugins: [createPinia()], stubs: { RouterLink: true } } })
    await wrapper.get('button[data-scenario="custom"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="project-capability-picker"]').exists()).toBe(true))
    await wrapper.get('[data-testid="capability-mode-custom"]').trigger('click')
    await wrapper.get('[data-testid="project-name-input"]').setValue('无 Prompt Git 项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('https://git.example.com/team/app.git')

    const selects = wrapper.findAllComponents(ElSelect)
    const textSelect = selects.find((select) => select.attributes('data-testid') === 'text-model-select')
    const multimodalSelect = selects.find((select) => select.attributes('data-testid') === 'multimodal-model-select')
    if (!textSelect || !multimodalSelect) throw new Error('模型选择器未渲染')
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeUndefined()
    await wrapper.get('form.create-layout').trigger('submit')
    await flushPromises()

    expect(provision).toHaveBeenCalledWith(expect.objectContaining({
      scenario: 'custom',
      type: 'git',
      promptId: undefined,
      repositories: [expect.objectContaining({ source: 'https://git.example.com/team/app.git' })],
    }))
  })

  it('keeps a scenario template required while template mode is selected', async () => {
    vi.spyOn(projectApi, 'getPlatformRootStatusRequest').mockResolvedValue({ configured: true, usable: true, status: 'READY', message: '平台根目录可用' })
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([])

    const wrapper = mount(ProjectCreatePage, { global: { plugins: [createPinia()], stubs: { RouterLink: true } } })
    await wrapper.get('button[data-scenario="custom"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="project-capability-picker"]').exists()).toBe(true))
    await wrapper.get('[data-testid="project-name-input"]').setValue('缺少模板的项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('https://git.example.com/team/app.git')

    const selects = wrapper.findAllComponents(ElSelect)
    const textSelect = selects.find((select) => select.attributes('data-testid') === 'text-model-select')
    const multimodalSelect = selects.find((select) => select.attributes('data-testid') === 'multimodal-model-select')
    if (!textSelect || !multimodalSelect) throw new Error('模型选择器未渲染')
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeDefined()
  })
})
