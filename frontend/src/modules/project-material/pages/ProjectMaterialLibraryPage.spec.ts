import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import ProjectMaterialLibraryPage from './ProjectMaterialLibraryPage.vue'

describe('ProjectMaterialLibraryPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the project-scoped list and split editor preview', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
    await router.push('/projects/project-nexum/materials')
    await router.isReady()
    const wrapper = mount(ProjectMaterialLibraryPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(wrapper.text()).toContain('项目上下文说明'))
    expect(wrapper.text()).toContain('项目资料库')
    expect(wrapper.text()).toContain('项目上下文说明')
    expect(wrapper.find('[aria-label="Markdown 正文"]').exists()).toBe(true)
    expect(wrapper.find('.preview-pane').exists()).toBe(true)
    expect(wrapper.find('.markdown-body h1').exists()).toBe(true)
  })

  it('keeps the draft and exposes a retry when autosave fails', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
    await router.push('/projects/project-nexum/materials')
    await router.isReady()
    const wrapper = mount(ProjectMaterialLibraryPage, { global: { plugins: [createPinia(), router] } })
    await vi.waitFor(() => expect(wrapper.find('[aria-label="Markdown 正文"]').exists()).toBe(true))

    mockApiControl.failNext('/projects/project-nexum/materials/material-overview', new ApiError(409, 'PROJECT_MATERIAL_VERSION_CONFLICT', '资料版本已更新'))
    const draft = '# 保留本地草稿\n\n这段内容不应因为保存失败而丢失。'
    await wrapper.get('[aria-label="Markdown 正文"]').setValue(draft)
    await wrapper.get('.editor-actions .primary-button').trigger('click')

    await vi.waitFor(() => expect(wrapper.text()).toContain('保存失败，可重试'))
    expect((wrapper.get('[aria-label="Markdown 正文"]').element as HTMLTextAreaElement).value).toBe(draft)
    expect(wrapper.text()).toContain('资料已被其他人修改')
  })

  it('does not discard a dirty draft when new material is cancelled', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
    await router.push('/projects/project-nexum/materials')
    await router.isReady()
    const wrapper = mount(ProjectMaterialLibraryPage, { global: { plugins: [createPinia(), router] } })
    await vi.waitFor(() => expect(wrapper.find('[aria-label="资料标题"]').exists()).toBe(true))

    await wrapper.get('[aria-label="资料标题"]').setValue('未保存标题')
    const confirmSpy = vi.fn().mockReturnValue(false)
    vi.stubGlobal('confirm', confirmSpy)
    await wrapper.get('.header-actions .primary-button').trigger('click')

    expect(confirmSpy).toHaveBeenCalled()
    expect((wrapper.get('[aria-label="资料标题"]').element as HTMLInputElement).value).toBe('未保存标题')
    vi.unstubAllGlobals()
  })
})
