import { mount, type VueWrapper } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { setLocale } from '@/i18n'
import MaterialAttachmentPreview from '../components/MaterialAttachmentPreview.vue'
import MaterialDetailDrawer from '../components/MaterialDetailDrawer.vue'
import MaterialMarkdownEditor from '../components/MaterialMarkdownEditor.vue'
import ProjectMaterialLibraryPage from './ProjectMaterialLibraryPage.vue'

vi.mock('../components/MaterialAttachmentPreview.vue', async () => {
  const { defineComponent, h } = await import('vue')
  return { default: defineComponent({ name: 'MaterialAttachmentPreview', props: { materialId: { type: String, required: true } }, setup: (props) => () => h('div', { class: 'attachment-preview-stub', 'data-testid': 'attachment-preview-stub' }, props.materialId) }) }
})

const q = <T extends Element = HTMLElement>(selector: string): T | null => document.body.querySelector<T>(selector)
const qa = (selector: string): HTMLElement[] => Array.from(document.body.querySelectorAll<HTMLElement>(selector))

async function mountPage() {
  const pinia = createPinia()
  const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
  await router.push('/projects/project-nexum/materials')
  await router.isReady()
  const wrapper = mount(ProjectMaterialLibraryPage, { attachTo: document.body, global: { plugins: [pinia, router] } })
  await vi.waitFor(() => expect(document.querySelector('.materials-table')).not.toBeNull())
  return wrapper
}

describe('ProjectMaterialLibraryPage', () => {
  let wrapper: VueWrapper | undefined

  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    setLocale('zh')
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    setLocale('zh')
    vi.restoreAllMocks()
  })

  it('renders an Element Plus compact list with pill tabs and no split sidebar editor', async () => {
    wrapper = await mountPage()
    expect(wrapper.find('h1').text()).toBe('项目资料库')
    expect(wrapper.find('.material-list').exists()).toBe(false)
    expect(q('[data-testid="materials-table"]')).not.toBeNull()
    expect(q('[data-testid="open-upload-drawer"]')).not.toBeNull()
    expect(qa('[data-type-tab]').length).toBeGreaterThanOrEqual(5)
    expect(wrapper.text()).not.toContain('不绑定 Git 分支')
  })

  it('opens Markdown editor drawer with id-only component contracts and protects draft on failed save', async () => {
    wrapper = await mountPage()
    await wrapper.get('[data-testid="preview-material-overview"]').trigger('click')
    await vi.waitFor(() => expect(q('[aria-label="Markdown 正文"]')).not.toBeNull())

    const drawerComp = wrapper.findComponent(MaterialDetailDrawer)
    const editorComp = wrapper.findComponent(MaterialMarkdownEditor)
    expect(Object.keys(drawerComp.props())).toEqual(['materialId'])
    expect(Object.keys(editorComp.props())).toEqual(['materialId'])

    mockApiControl.failNext('/projects/project-nexum/materials/material-overview', new ApiError(409, 'PROJECT_MATERIAL_VERSION_CONFLICT', '资料版本已更新'))
    const draft = '# 保留本地草稿\n\n这段内容不应因为保存失败而丢失。'
    const textarea = q<HTMLTextAreaElement>('[aria-label="Markdown 正文"]')!
    textarea.value = draft
    textarea.dispatchEvent(new Event('input', { bubbles: true }))
    await wrapper.vm.$nextTick()
    ;(q<HTMLButtonElement>('[data-testid="save-material-button"]')!).click()

    await vi.waitFor(() => expect(q('#md-save-error-banner')).not.toBeNull())
    expect(q<HTMLTextAreaElement>('[aria-label="Markdown 正文"]')!.value).toBe(draft)
    expect(q('#md-save-error-banner')!.textContent).toContain('资料已被其他人修改')

    ;(q<HTMLButtonElement>('[data-testid="retry-save-button"]')!).click()
    await vi.waitFor(() => expect(q('#md-save-error-banner')).toBeNull())
    expect(q<HTMLTextAreaElement>('[aria-label="Markdown 正文"]')!.value).toBe(draft)
  })

  it('opens PDF preview component via id-only contract', async () => {
    wrapper = await mountPage()
    await wrapper.get('[data-testid="preview-material-expense-pdf"]').trigger('click')
    await vi.waitFor(() => expect(q('[data-testid="attachment-preview-stub"]')).not.toBeNull())
    const previewComp = wrapper.findComponent(MaterialAttachmentPreview)
    expect(Object.keys(previewComp.props())).toEqual(['materialId'])
  })

  it('uploads once on repeated clicks and auto-opens preview only after confirmed success', async () => {
    wrapper = await mountPage()
    ;(q<HTMLButtonElement>('[data-testid="open-upload-drawer"]')!).click()
    await vi.waitFor(() => expect(q('.el-upload input[type="file"]')).not.toBeNull())

    const fileInput = q<HTMLInputElement>('.el-upload input[type="file"]')!
    Object.defineProperty(fileInput, 'files', { value: [new File(['# 季度总结'], '季度总结.md', { type: 'text/markdown' })], configurable: true })
    fileInput.dispatchEvent(new Event('change', { bubbles: true }))
    await wrapper.vm.$nextTick()

    mockApiControl.setDelay(150)
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const submit = q<HTMLButtonElement>('[data-testid="submit-upload-button"]')!
    submit.click()
    submit.click()

    await vi.waitFor(() => expect(q('[data-testid="material-detail-drawer"]')).not.toBeNull(), { timeout: 4000 })
    expect(q('[data-testid="submit-upload-button"]')).toBeNull()
    const uploadCalls = requestSpy.mock.calls.filter(([req]) => req.method === 'POST' && req.body instanceof FormData)
    expect(uploadCalls).toHaveLength(1)
    expect(q('.material-upload-success-banner')?.textContent).toContain('资料已上传')
  })

  it('requires explicit confirmation before deprecating and keeps dialog open on failure', async () => {
    wrapper = await mountPage()
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    await wrapper.get('[data-testid="row-more-material-api"]').trigger('click')
    await vi.waitFor(() => expect(q('[data-testid="deprecate-material-api"]')).not.toBeNull())
    ;(q<HTMLElement>('[data-testid="deprecate-material-api"]')!).click()
    await vi.waitFor(() => expect(q('[data-testid="confirm-lifecycle-button"]')).not.toBeNull())

    expect(requestSpy.mock.calls.filter(([req]) => req.path.includes('/deprecate'))).toHaveLength(0)

    mockApiControl.failNext('/projects/project-nexum/materials/material-api/deprecate', new ApiError(503, 'MATERIAL_UNAVAILABLE', '状态更新失败'))
    mockApiControl.setDelay(100)
    ;(q<HTMLButtonElement>('[data-testid="confirm-lifecycle-button"]')!).click()
    await vi.waitFor(() => expect(q('[data-testid="lifecycle-error"]')).not.toBeNull(), { timeout: 2000 })
    expect(q('[data-testid="confirm-lifecycle-button"]')).not.toBeNull()
    expect(requestSpy.mock.calls.filter(([req]) => req.path.includes('/deprecate'))).toHaveLength(1)

    ;(q<HTMLButtonElement>('[data-testid="confirm-lifecycle-button"]')!).click()
    await vi.waitFor(() => expect(q('[data-testid="confirm-lifecycle-button"]')).toBeNull(), { timeout: 2000 })
    expect(wrapper.find('[data-testid="preview-material-api"]').exists()).toBe(false)
  })

  it('keeps the same ElTable DOM instance during a one-second delayed refresh', async () => {
    wrapper = await mountPage()
    const tableNode = q('.materials-table .el-table')
    expect(tableNode).not.toBeNull()

    mockApiControl.setDelay(1000)
    ;(q<HTMLButtonElement>('[data-testid="refresh-materials-button"]')!).click()
    await wrapper.vm.$nextTick()

    expect(q('.materials-table .el-table')).toBe(tableNode)
    expect(q('.list-skeleton')).toBeNull()

    await vi.waitFor(() => expect(q('.materials-table.is-refreshing')).toBeNull(), { timeout: 3000 })
    expect(q('.materials-table .el-table')).toBe(tableNode)
  })

  it('supports English i18n and a permission-denied state without fake empty actions', async () => {
    wrapper = await mountPage()
    setLocale('en')
    await wrapper.vm.$nextTick()
    expect(wrapper.find('h1').text()).toBe('Project Materials')
    expect(q('[data-testid="open-upload-drawer"]')?.textContent).toContain('Upload file')
    wrapper.unmount()
    wrapper = undefined
    document.body.innerHTML = ''

    resetMockApi()
    mockApiControl.failNext('/projects/project-nexum/materials', new ApiError(403, 'FORBIDDEN', '无权限'))
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
    await router.push('/projects/project-nexum/materials')
    await router.isReady()
    wrapper = mount(ProjectMaterialLibraryPage, { attachTo: document.body, global: { plugins: [createPinia(), router] } })
    await vi.waitFor(() => expect(q('[data-testid="permission-denied-state"]')).not.toBeNull())
    expect(q('[data-testid="permission-denied-state"]')?.textContent).not.toContain('上传资料')
  })
})
