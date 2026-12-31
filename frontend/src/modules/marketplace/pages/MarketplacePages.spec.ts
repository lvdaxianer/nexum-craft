import { flushPromises, mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { createPinia } from 'pinia'
import { ElSelect } from 'element-plus'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import MySkillsPage from './MySkillsPage.vue'
import McpMarketplacePage from './McpMarketplacePage.vue'
import ModelMarketplacePage from './ModelMarketplacePage.vue'
import { useMarketplaceStore } from '../stores/marketplace.store'
import * as marketplaceApi from '../api'
import type { SkillResource } from '../skill.types'
import type { SkillVersion } from '../skill.types'

function buildSkill(overrides: Partial<SkillResource>): SkillResource {
  return {
    id: 'skill-1',
    name: 'Skill 示例',
    description: '',
    tags: [],
    originalFilename: 'skill.zip',
    contentType: 'application/zip',
    fileSize: 128,
    sha256: 'sha256-demo',
    version: 1,
    lockVersion: 1,
    reviewStatus: 'PENDING',
    reviewComment: null,
    reviewedBy: null,
    reviewedAt: null,
    enabled: false,
    publicationStatus: 'OFFLINE',
    current: true,
    resourceLockVersion: 1,
    ...overrides,
  }
}

function dialogOverlayStyle(wrapper: ReturnType<typeof mount>, testId: string): string {
  const dialog = wrapper.find(`[data-testid="${testId}"]`)
  return dialog.exists() ? dialog.element.closest('.el-overlay')?.getAttribute('style') ?? '' : ''
}

describe('marketplace pages', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the Skill marketplace view', async () => {
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('SKILL MARKETPLACE')
  })

  it('renders the personal Skill library with its synchronization marker', async () => {
    const personal = buildSkill({ id: 'personal-skill', name: '我的审查助手', personal: true, reviewStatus: 'APPROVED', enabled: true })
    vi.spyOn(marketplaceApi, 'listPersonalSkillsRequest').mockResolvedValue([personal])
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const wrapper = mount(MySkillsPage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.get('[data-testid="my-skills-panel"]').text()).toContain('我的 Skill')
    expect(wrapper.get('[data-testid="personal-skill-personal-skill"]').text()).toContain('我的审查助手')
    expect(wrapper.get('[data-testid="personal-sync-status"]').text()).toContain('等待会话同步')
  })

  it('keeps the personal upload drawer open and preserves the error for retry', async () => {
    vi.spyOn(marketplaceApi, 'listPersonalSkillsRequest').mockResolvedValue([])
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const upload = vi.spyOn(marketplaceApi, 'uploadPersonalSkillResourceRequest').mockRejectedValue(new Error('个人 Skill 校验失败'))
    const wrapper = mount(MySkillsPage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="personal-skill-upload-button"]').trigger('click')
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'personal.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    expect(wrapper.find('[data-testid="skill-upload-dialog"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="my-skills-panel"]').text()).toContain('个人 Skill 校验失败')
  })

  it('renders the MCP marketplace view', async () => {
    const wrapper = mount(McpMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('MCP')
  })

  it('keeps the MCP upload dialog and selected file after an upload failure', async () => {
    const upload = vi.spyOn(marketplaceApi, 'uploadMcpResourceRequest').mockRejectedValue(new Error('配置校验失败'))
    const wrapper = mount(McpMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()
    await wrapper.get('[data-testid="mcp-upload-button"]').trigger('click')
    const input = wrapper.get('[data-testid="mcp-upload-upload"] input[type="file"]')
    Object.defineProperty(input.element, 'files', { value: [new File(['{}'], 'weather.json', { type: 'application/json' })] })
    await input.trigger('change')
    await wrapper.get('[data-testid="mcp-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    expect(wrapper.get('[data-testid="mcp-upload-dialog"]').attributes('data-testid')).toBe('mcp-upload-dialog')
    expect(wrapper.findAll('.el-drawer').length).toBeGreaterThan(0)
    expect(wrapper.find('.el-dialog').exists()).toBe(false)
    expect(wrapper.get('[data-testid="mcp-upload-file-summary"]').text()).toContain('weather.json')
    expect(wrapper.get('[data-testid="mcp-upload-error"]').text()).toContain('配置校验失败')
  })

  it('shows MCP format examples and applies the selected example as an upload file', async () => {
    const upload = vi.spyOn(marketplaceApi, 'uploadMcpResourceRequest').mockResolvedValue({
      id: 'mcp-example', name: '远程工具服务', description: '', transport: 'HTTP', status: 'PENDING',
      currentVersion: 1, resourceLockVersion: 0, enabled: false, reviewComment: null, createdAt: '', updatedAt: '',
    })
    const wrapper = mount(McpMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()
    await wrapper.get('[data-testid="mcp-upload-button"]').trigger('click')

    expect(wrapper.get('[data-testid="mcp-example-code"]').text()).toContain('@playwright/mcp@latest')
    await wrapper.get('[data-testid="mcp-example-tab-playwright-cdp"]').trigger('click')
    expect(wrapper.get('[data-testid="mcp-example-code"]').text()).toContain('--cdp-endpoint=http://127.0.0.1:9222')
    await wrapper.get('[data-testid="mcp-example-tab-stdio-env-yaml"]').trigger('click')
    expect(wrapper.get('[data-testid="mcp-example-code"]').text()).toContain("${GITHUB_TOKEN}")
    await wrapper.get('[data-testid="mcp-example-tab-remote-http"]').trigger('click')
    expect(wrapper.get('[data-testid="mcp-example-code"]').text()).toContain('"transport": "HTTP"')

    await wrapper.get('[data-testid="mcp-example-use"]').trigger('click')
    expect(wrapper.get('[data-testid="mcp-upload-file-summary"]').text()).toContain('remote-http-mcp.json')
    await wrapper.get('[data-testid="mcp-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    const uploadedFile = upload.mock.calls[0][0]
    expect(uploadedFile.name).toBe('remote-http-mcp.json')
    const body = JSON.parse(await uploadedFile.text())
    expect(body).toMatchObject({ transport: 'HTTP', url: 'https://mcp.example.com/sse', headers: { Authorization: '${MCP_TOKEN}' } })
    expect(body).not.toHaveProperty('env')
  })

  it('approves a pending MCP and shows its platform-global availability', async () => {
    const wrapper = mount(McpMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()
    await vi.waitFor(() => expect(wrapper.get('[data-testid="mcp-approve-mcp-repo"]').attributes('data-testid')).toBe('mcp-approve-mcp-repo'))

    await wrapper.get('[data-testid="mcp-approve-mcp-repo"]').trigger('click')
    expect(wrapper.findAll('.el-drawer').length).toBeGreaterThan(0)
    expect(wrapper.find('.el-dialog').exists()).toBe(false)
    await wrapper.get('[data-testid="mcp-review-dialog"] form').trigger('submit')
    await flushPromises()
    await vi.waitFor(() => expect(wrapper.get('[data-testid="mcp-card-mcp-repo"]').text()).toContain('平台全局可用'))

    expect(wrapper.get('[data-testid="mcp-card-mcp-repo"]').text()).toContain('平台全局可用')
    expect(wrapper.get('[data-testid="mcp-card-mcp-repo"]').text()).not.toContain('待审核')
  })

  it('renders reviewed and pending Skill tabs without project reference controls', async () => {
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })

    expect(wrapper.text()).toContain('已审核')
    expect(wrapper.text()).toContain('待审核')
    expect(wrapper.text()).not.toContain('引用到项目')
    expect(wrapper.text()).not.toContain('当前项目')
  })

  it('shows explicit published and unpublished badges on reviewed Skill cards', async () => {
    const published = buildSkill({ id: 'skill-pub', name: '已发布技能', reviewStatus: 'APPROVED', enabled: true, publicationStatus: 'PUBLIC' })
    const unpublished = buildSkill({ id: 'skill-off', name: '未发布技能', reviewStatus: 'APPROVED', enabled: false, publicationStatus: 'OFFLINE' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockImplementation(async (query = {}) => (
      query.reviewStatus === 'PENDING'
        ? { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 }
        : { items: [published, unpublished], page: 1, pageSize: 20, total: 2, totalPages: 1 }
    ))
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.get('[data-testid="skill-card-skill-pub"]').get('[data-testid="skill-publication-status"]').text()).toContain('已发布')
    expect(wrapper.get('[data-testid="skill-card-skill-off"]').get('[data-testid="skill-publication-status"]').text()).toContain('未发布')
  })

  it('shows global reference only for the current enabled reviewed Skill', async () => {
    const eligible = buildSkill({ id: 'skill-global', name: '可全局引用', reviewStatus: 'APPROVED', enabled: true, current: true })
    const disabled = buildSkill({ id: 'skill-global-disabled', name: '已停用', reviewStatus: 'APPROVED', enabled: false, current: true })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockImplementation(async (query = {}) => (
      query.reviewStatus === 'PENDING'
        ? { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 }
        : { items: [eligible, disabled], page: 1, pageSize: 20, total: 2, totalPages: 1 }
    ))
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.get('[data-testid="skill-card-skill-global"]').get('[data-testid="skill-toggle-global-button"]').text()).toContain('引用全局')
    expect(wrapper.get('[data-testid="skill-card-skill-global-disabled"]').find('[data-testid="skill-toggle-global-button"]').exists()).toBe(false)
  })

  it('shows Runtime global status independently from publication status', async () => {
    const referenced = buildSkill({ id: 'skill-global-status', reviewStatus: 'APPROVED', enabled: true, globalReferenced: true, publicationStatus: 'OFFLINE' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [referenced], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    const card = wrapper.get('[data-testid="skill-card-skill-global-status"]')
    expect(card.get('[data-testid="skill-global-status"]').text()).toContain('Runtime 全局')
    expect(card.get('[data-testid="skill-publication-status"]').text()).toContain('未发布')
  })

  it('filters reviewed Skill cards by publication, enabled, and global reference status', async () => {
    const published = buildSkill({ id: 'skill-design', name: 'system-design', reviewStatus: 'APPROVED', enabled: true, publicationStatus: 'PUBLIC', globalReferenced: true })
    const offline = buildSkill({ id: 'skill-review', name: 'code-review', reviewStatus: 'APPROVED', enabled: true, publicationStatus: 'OFFLINE', globalReferenced: false })
    const disabled = buildSkill({ id: 'skill-draft', name: 'draft-helper', reviewStatus: 'APPROVED', enabled: false, publicationStatus: 'OFFLINE' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [published, offline, disabled], page: 1, pageSize: 20, total: 3, totalPages: 1 })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.get('[data-testid="skill-card-skill-design"]').get('[data-testid="skill-enabled-status"]').text()).toContain('已启用')
    expect(wrapper.get('[data-testid="skill-card-skill-draft"]').get('[data-testid="skill-enabled-status"]').text()).toContain('已停用')
    const selectFilter = async (testId: string, value: string) => {
      const select = wrapper.findAllComponents(ElSelect).find((item) => item.attributes('data-testid') === testId)
      select?.vm.$emit('update:modelValue', value)
      await nextTick()
    }

    await selectFilter('skill-filter-publication', 'PUBLIC')
    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(1)
    expect(wrapper.find('[data-testid="skill-card-skill-design"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('已审核资源：1 / 3')

    await selectFilter('skill-filter-publication', 'all')
    await selectFilter('skill-filter-enabled', 'disabled')
    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(1)
    expect(wrapper.find('[data-testid="skill-card-skill-draft"]').exists()).toBe(true)

    await selectFilter('skill-filter-enabled', 'all')
    await selectFilter('skill-filter-global', 'referenced')
    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(1)
    expect(wrapper.find('[data-testid="skill-card-skill-design"]').exists()).toBe(true)

    await wrapper.get('[data-testid="skill-filter-clear"]').trigger('click')
    await nextTick()
    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(3)
  })

  it('shows a filtered empty state and restores cards when clearing filters', async () => {
    const offline = buildSkill({ id: 'skill-offline', name: '未发布技能', reviewStatus: 'APPROVED', enabled: true, publicationStatus: 'OFFLINE' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [offline], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    const select = wrapper.findAllComponents(ElSelect).find((item) => item.attributes('data-testid') === 'skill-filter-publication')
    select?.vm.$emit('update:modelValue', 'PUBLIC')
    await nextTick()

    expect(wrapper.find('[data-testid^="skill-card-"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('没有匹配当前状态筛选的 Skill')

    await wrapper.get('[data-testid="skill-empty-clear"]').trigger('click')
    await nextTick()
    expect(wrapper.find('[data-testid="skill-card-skill-offline"]').exists()).toBe(true)
  })

  it('debounces keyword search and queries reviewed Skills by name', async () => {
    const request = vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('input[data-testid="skill-filter-keyword"]').setValue('架构')
    expect(request).toHaveBeenCalledTimes(1)
    await new Promise((resolve) => setTimeout(resolve, 350))
    await flushPromises()

    expect(request).toHaveBeenLastCalledWith({ reviewStatus: 'REVIEWED', keyword: '架构', page: 1, pageSize: 20 })
  })

  it('renders one card for duplicate versions of the same logical Skill', async () => {
    const v1 = buildSkill({ id: 'skill-duplicate', name: '同名助手', version: 1, current: false })
    const v2 = buildSkill({ id: 'skill-duplicate', name: '同名助手', version: 2, current: true, reviewStatus: 'APPROVED' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [v1, v2], page: 1, pageSize: 20, total: 2, totalPages: 1 })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(1)
    expect(wrapper.text()).toContain('v2')
    expect(wrapper.text()).toContain('已审核资源：1')
  })

  it('keeps full skill description accessible while clamping the card preview', async () => {
    const longDescription = 'Develop and review architecture-oriented technical solutions. '.repeat(12)
    const skill = buildSkill({
      name: 'system-design-with-a-very-long-skill-name',
      description: longDescription,
      tags: ['architecture', 'backend', 'cloud', 'review', 'design'],
    })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({
      items: [skill], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    const card = wrapper.get('[data-testid="skill-card-skill-1"]')
    expect(card.get('.resource-card__title').attributes('title')).toBe(skill.name)
    expect(card.get('[data-testid="skill-description-preview"]').attributes('title')).toBe(longDescription)
    expect(card.get('[data-testid="skill-description-preview"]').classes()).toContain('resource-card__description')
  })

  it('renders one pending card for duplicate pending versions of the same logical Skill', async () => {
    const pendingV2 = buildSkill({ id: 'skill-pending-duplicate', name: '待审核助手', version: 2, current: false, reviewStatus: 'PENDING' })
    const pendingV3 = buildSkill({ id: 'skill-pending-duplicate', name: '待审核助手', version: 3, current: false, reviewStatus: 'PENDING' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockImplementation(async (query = {}) => (
      query.reviewStatus === 'PENDING'
        ? { items: [pendingV2, pendingV3], page: 1, pageSize: 20, total: 2, totalPages: 1 }
        : { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 }
    ))
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.findAll('.skill-tabs .el-tabs__item')[1].trigger('click')
    await flushPromises()

    expect(wrapper.findAll('[data-testid^="skill-card-"]')).toHaveLength(1)
    expect(wrapper.text()).toContain('v3')
    expect(wrapper.text()).toContain('待审核资源：1')
  })

  it('keeps the upload dialog open and shows the error when the upload is rejected', async () => {
    const upload = vi.spyOn(marketplaceApi, 'uploadSkillResourceRequest').mockRejectedValue(new Error('同名 Skill 已启用，不能覆盖'))
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })

    await wrapper.get('[data-testid="skill-upload-button"]').trigger('click')
    expect(wrapper.find('input[placeholder="例如：代码审查助手"]').exists()).toBe(false)
    expect(wrapper.find('textarea[placeholder="说明 Skill 的用途"]').exists()).toBe(false)
    expect(wrapper.find('input[placeholder="多个标签用逗号分隔"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="skill-upload-upload"]').exists()).toBe(true)
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    expect(wrapper.find('[data-testid="skill-upload-dialog"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('同名 Skill 已启用，不能覆盖')
  })

  it('keeps the selected file and allows retry after a rejected upload', async () => {
    const upload = vi.spyOn(marketplaceApi, 'uploadSkillResourceRequest').mockRejectedValue(new Error('同名 Skill 已启用，不能覆盖'))
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })

    await wrapper.get('[data-testid="skill-upload-button"]').trigger('click')
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.find('[data-testid="skill-upload-file-summary"]').exists()).toBe(true)
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="skill-upload-dialog"]').exists()).toBe(true)
  })

  it('shows a neutral message when the upload creates no skills', async () => {
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const upload = vi.spyOn(marketplaceApi, 'uploadSkillResourceRequest').mockResolvedValue([])
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    await wrapper.get('[data-testid="skill-upload-button"]').trigger('click')
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    expect(document.body.textContent).toContain('未创建任何 Skill')
    expect(document.body.textContent).not.toContain('成功创建 0 个 Skill')
  })

  it('switches to the pending tab after a successful upload', async () => {
    const pendingSkill = buildSkill({ id: 'skill-new', name: '提交信息助手', reviewStatus: 'PENDING' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    vi.spyOn(marketplaceApi, 'uploadSkillResourceRequest').mockResolvedValue([pendingSkill])
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    await wrapper.get('[data-testid="skill-upload-button"]').trigger('click')
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(dialogOverlayStyle(wrapper, 'skill-upload-dialog')).toContain('display: none')
    expect(wrapper.get('.skill-tabs .el-tabs__item.is-active').text()).toBe('待审核')
    expect(wrapper.text()).toContain('提交信息助手')
    expect(document.body.textContent).toContain('成功创建 1 个 Skill：提交信息助手')
  })

  it('reports every created skill after a multi-skill upload', async () => {
    const first = buildSkill({ id: 'skill-a', name: '代码审查助手', reviewStatus: 'PENDING' })
    const second = buildSkill({ id: 'skill-b', name: '文档审查助手', reviewStatus: 'PENDING' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const upload = vi.spyOn(marketplaceApi, 'uploadSkillResourceRequest').mockResolvedValue([first, second])
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    await wrapper.get('[data-testid="skill-upload-button"]').trigger('click')
    const uploadInput = wrapper.get('[data-testid="skill-upload-upload"] input[type="file"]')
    Object.defineProperty(uploadInput.element, 'files', { value: [new File(['SKILL.md'], 'multi.zip', { type: 'application/zip' })] })
    await uploadInput.trigger('change')
    await wrapper.get('[data-testid="skill-upload-form"]').trigger('submit')
    await flushPromises()

    expect(upload).toHaveBeenCalledOnce()
    expect(dialogOverlayStyle(wrapper, 'skill-upload-dialog')).toContain('display: none')
    expect(wrapper.get('.skill-tabs .el-tabs__item.is-active').text()).toBe('待审核')
    expect(document.body.textContent).toContain('成功创建 2 个 Skill：代码审查助手、文档审查助手')
  })

  it('closes the review dialog and switches to the reviewed tab after approval', async () => {
    const pendingSkill = buildSkill({ id: 'skill-review', name: '代码审查助手', reviewStatus: 'PENDING' })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockImplementation(async (query = {}) => (
      query.reviewStatus === 'PENDING'
        ? { items: [pendingSkill], page: 1, pageSize: 20, total: 1, totalPages: 1 }
        : { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 }
    ))
    const review = vi.spyOn(marketplaceApi, 'reviewSkillResourceRequest').mockResolvedValue({ ...pendingSkill, reviewStatus: 'APPROVED', lockVersion: 2 })
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()
    await wrapper.findAll('.skill-tabs .el-tabs__item')[1].trigger('click')
    await flushPromises()

    await wrapper.get('[data-testid="skill-approve-button"]').trigger('click')
    expect(wrapper.find('[data-testid="skill-review-dialog"]').exists()).toBe(true)
    await wrapper.get('[data-testid="skill-review-submit"]').trigger('click')
    await flushPromises()

    expect(review).toHaveBeenCalledOnce()
    expect(dialogOverlayStyle(wrapper, 'skill-review-dialog')).toContain('display: none')
    expect(wrapper.get('.skill-tabs .el-tabs__item.is-active').text()).toBe('已审核')
  })

  it('opens version history and exposes an explicit current-version action', async () => {
    const approved = buildSkill({ id: 'skill-versioned', name: '版本化助手', reviewStatus: 'APPROVED', enabled: true })
    const versions: SkillVersion[] = [
      { id: 'v1', skillId: 'skill-versioned', name: approved.name, description: '旧版本', originalFilename: 'v1.zip', contentType: 'application/zip', fileSize: 10, sha256: 'sha-v1', version: 1, lockVersion: 2, reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null, current: false },
      { id: 'v2', skillId: 'skill-versioned', name: approved.name, description: '当前版本', originalFilename: 'v2.zip', contentType: 'application/zip', fileSize: 20, sha256: 'sha-v2', version: 2, lockVersion: 3, reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null, current: true },
    ]
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [approved], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const listVersions = vi.spyOn(marketplaceApi, 'listSkillVersionsRequest').mockResolvedValue({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    const pinia = createPinia()
    const store = useMarketplaceStore(pinia)
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [pinia] } })
    await flushPromises()

    await wrapper.get('[data-testid="skill-version-history-button"]').trigger('click')
    await flushPromises()
    await nextTick()

    expect(listVersions).toHaveBeenCalledWith('skill-versioned', { page: 1, pageSize: 20 })
    expect(store.skillVersions['skill-versioned']?.total).toBe(2)
    expect(wrapper.find('[data-testid="skill-version-drawer"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('v1')
    expect(wrapper.text()).toContain('切换为当前版本')
  })

  it('reviews a pending version from the version drawer', async () => {
    const approved = buildSkill({ id: 'skill-versioned', name: '版本化助手', reviewStatus: 'APPROVED', enabled: true })
    const versions: SkillVersion[] = [
      { id: 'v2', skillId: 'skill-versioned', name: approved.name, description: '待审核版本', originalFilename: 'v2.zip', contentType: 'application/zip', fileSize: 20, sha256: 'sha-v2', version: 2, lockVersion: 5, reviewStatus: 'PENDING', reviewComment: null, reviewedBy: null, reviewedAt: null, current: false },
      { id: 'v1', skillId: 'skill-versioned', name: approved.name, description: '当前版本', originalFilename: 'v1.zip', contentType: 'application/zip', fileSize: 10, sha256: 'sha-v1', version: 1, lockVersion: 2, reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null, current: true },
    ]
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [approved], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    vi.spyOn(marketplaceApi, 'listSkillVersionsRequest').mockResolvedValue({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    const reviewVersion = vi.spyOn(marketplaceApi, 'reviewSkillVersionRequest').mockResolvedValue({ ...versions[0], reviewStatus: 'APPROVED' })
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="skill-version-history-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="skill-version-approve-button"]').trigger('click')
    expect(wrapper.text()).toContain('通过 v2 审核')

    await wrapper.get('[data-testid="skill-review-submit"]').trigger('click')
    await flushPromises()

    expect(reviewVersion).toHaveBeenCalledWith('skill-versioned', 2, { decision: 'APPROVE', comment: undefined, version: 5 })
    expect(dialogOverlayStyle(wrapper, 'skill-review-dialog')).toContain('display: none')
  })

  it('renders the model marketplace view', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('模型')
  })

  it('opens the model form in a right-side drawer', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')

    expect(wrapper.find('[data-testid="model-form-drawer"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="model-form"]').exists()).toBe(true)
    expect((wrapper.get('input[type="number"]').element as HTMLInputElement).value).toBe('')
    expect(wrapper.find('[data-testid="model-default-button"]').exists()).toBe(false)
    expect(wrapper.find('.el-checkbox').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('设为该类型默认模型')
    expect(wrapper.text()).toContain('探测并保存')
  })

  it('opens the edit form with the selected model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-edit-button"]').trigger('click')

    expect(wrapper.text()).toContain('编辑模型')
    expect(wrapper.text()).toContain('Nexum Code Pro')
  })

  it('probes a model from its card and renders the measured latency', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-probe-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('连接正常')
    expect(document.body.textContent).toContain('模型探测成功，耗时 128 ms')
  })

  it('requires confirmation before deleting a model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    const deleteButtons = wrapper.findAll('[data-testid="model-delete-button"]')
    await deleteButtons[1].trigger('click')

    expect(wrapper.text()).toContain('确认删除“Reasoning Large”？')
  })

  it('requires confirmation before disabling an enabled model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    const toggleButtons = wrapper.findAll('[data-testid="model-toggle-enabled-button"]')
    await toggleButtons[1].trigger('click')

    expect(wrapper.text()).toContain('确认停用模型？')
    expect(wrapper.text()).toContain('停用后，新的 Agent 会话将不能选择此模型')
    expect(wrapper.text()).not.toContain('模型已停用')
  })

  it('keeps requiring confirmation after a model is re-enabled', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    const toggleButton = () => wrapper.findAll('[data-testid="model-toggle-enabled-button"]')[1]
    const confirmButton = () => wrapper.get('[data-testid="action-confirm-submit"]')

    await toggleButton().trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="action-confirm-submit"]').exists()).toBe(true))
    await confirmButton().trigger('click')
    await vi.waitFor(() => expect(toggleButton().text()).toContain('启用'))
    await toggleButton().trigger('click')
    await vi.waitFor(() => expect(toggleButton().text()).toContain('停用'))
    await toggleButton().trigger('click')

    expect(wrapper.text()).toContain('确认停用模型？')
  })

  it('keeps the create drawer open when required form fields are missing', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请完善表单后再提交'))

    expect(wrapper.find('[data-testid="model-form-drawer"]').exists()).toBe(true)
  })

  it('does not submit an empty model form before required validation passes', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('请完善表单后再提交')
    expect(wrapper.text()).not.toContain('模型名称、服务来源和模型标识不能为空')
  })

  it('validates the URL value that is entered in the form', async () => {
    const pinia = createPinia()
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [pinia], stubs: { RouterLink: true } },
    })
    const store = useMarketplaceStore(pinia)

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('input[placeholder="例如：Nexum Code Pro"]').setValue('Test Model')
    await wrapper.get('input[placeholder="例如：nexum-code-pro"]').setValue('test-model')
    await wrapper.get('input[placeholder="例如：https://gateway.example.com/v1"]').setValue('http://localhost:9000/v1')
    await wrapper.get('input[type="number"]').setValue('65536')
    await wrapper.get('input[placeholder="请输入最大输出 token 数"]').setValue('32768')
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await flushPromises()

    expect(store.modelState.find((model) => model.model === 'test-model')?.accessUrl).toBe('http://localhost:9000/v1')
  })
})
