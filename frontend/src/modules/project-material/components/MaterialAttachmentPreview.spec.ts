import { mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { resetMockApi } from '@/api/mock-api'
import { buildSampleDocxBlob, buildSampleWorkbookBytes } from '@/mock/material-binaries'
import * as materialApi from '../api'
import type { ProjectMaterial } from '../api'
import { useProjectMaterialStore } from '../stores/project-material.store'
import MaterialAttachmentPreview from './MaterialAttachmentPreview.vue'

const fakePdfDocument = {
  numPages: 3,
  getPage: vi.fn(async () => ({
    getViewport: () => ({ width: 600, height: 840 }),
    render: () => ({ promise: Promise.resolve(), cancel: vi.fn() }),
  })),
  destroy: vi.fn(async () => undefined),
}

vi.mock('pdfjs-dist', () => ({
  GlobalWorkerOptions: { workerSrc: '' },
  getDocument: vi.fn(() => ({ promise: Promise.resolve(fakePdfDocument) })),
}))
vi.mock('pdfjs-dist/build/pdf.worker.min.mjs?url', () => ({ default: '/mock-pdf-worker.js' }))

function makeDetail(partial: Partial<ProjectMaterial> & { id: string }): ProjectMaterial {
  return {
    projectId: 'project-nexum', title: partial.id, originalFilename: null, contentType: null,
    fileSize: 100, downloadable: true, groupName: null, tags: [], status: 'ACTIVE',
    aiSearchable: false, currentVersion: 1, version: 1, createdAt: '2026-12-24T00:00:00Z',
    updatedAt: '2026-12-24T00:00:00Z', content: '', ...partial,
  } as ProjectMaterial
}

describe('MaterialAttachmentPreview', () => {
  let wrapper: VueWrapper | undefined

  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    fakePdfDocument.getPage.mockClear()
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  async function mountPreview(material: ProjectMaterial, blob: Blob) {
    vi.spyOn(materialApi, 'getProjectMaterialRequest').mockResolvedValue(material)
    vi.spyOn(materialApi, 'downloadProjectMaterialRequest').mockResolvedValue({ blob, filename: material.originalFilename || material.title })
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/', component: { template: '<div />' } }] })
    await router.push('/')
    await router.isReady()
    wrapper = mount(MaterialAttachmentPreview, {
      props: { materialId: material.id },
      global: { plugins: [createPinia(), router] },
    })
    return wrapper
  }

  it('accepts only the materialId prop and renders paginated PDF controls', async () => {
    const material = makeDetail({ id: 'p1', originalFilename: '报销.pdf', contentType: 'application/pdf' })
    const w = await mountPreview(material, new Blob(['%PDF-1.4']))

    expect(Object.keys(w.props())).toEqual(['materialId'])
    await vi.waitFor(() => expect(w.find('canvas[data-testid="pdf-canvas"]').exists()).toBe(true))
    expect(w.text()).toContain('/ 3')

    await w.get('[data-testid="pdf-next-page"]').trigger('click')
    await vi.waitFor(() => expect(w.text()).toContain('2 / 3'))
    expect(fakePdfDocument.getPage).toHaveBeenCalledWith(2)
  })

  it('unmounts PDF preview safely when the resolved document lacks a destroy method', async () => {
    const pdfjs = await import('pdfjs-dist')
    vi.mocked(pdfjs.getDocument).mockReturnValueOnce({
      promise: Promise.resolve({ numPages: 1, getPage: fakePdfDocument.getPage }),
    } as never)
    const material = makeDetail({ id: 'p-safe', originalFilename: '安全卸载.pdf', contentType: 'application/pdf' })
    const w = await mountPreview(material, new Blob(['%PDF-1.4']))
    await vi.waitFor(() => expect(w.find('canvas[data-testid="pdf-canvas"]').exists()).toBe(true))

    expect(() => w.unmount()).not.toThrow()
    wrapper = undefined
  })

  it('renders a real xlsx workbook with switchable sheet tabs and cell formulas', async () => {
    const material = makeDetail({ id: 'x1', originalFilename: '预算.xlsx', contentType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const bytes = await buildSampleWorkbookBytes()
    const w = await mountPreview(material, new Blob([bytes]))

    await vi.waitFor(() => expect(w.text()).toContain('部门预算'))
    await vi.waitFor(() => expect(w.text()).toContain('人力成本'))
    await w.findAll('[data-sheet-index] input[type="radio"]')[1].setValue(true)
    await vi.waitFor(() => expect(w.text()).toContain('订阅回款'))
    expect(w.findAll('[data-sheet-index]')[1].classes()).toContain('is-active')

    await w.find('[data-cell-ref="A4"]').trigger('click')
    expect(w.get('[data-testid="sheet-formula-bar"]').text()).toContain('A4')
  })

  it('renders sanitized html from a real docx file', async () => {
    const material = makeDetail({ id: 'w1', originalFilename: '需求.docx', contentType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' })
    const blob = await buildSampleDocxBlob()
    const w = await mountPreview(material, blob)

    await vi.waitFor(() => expect(w.text()).toContain('项目需求说明书'))
    await vi.waitFor(() => expect(w.text()).toContain('核心目标'))
  })

  it('explains legacy .doc limitation with a download action instead of trying to parse it', async () => {
    const material = makeDetail({ id: 'old-doc', originalFilename: '旧版合同.doc', contentType: 'application/msword' })
    const w = await mountPreview(material, new Blob(['binary']))

    await vi.waitFor(() => expect(w.text()).toContain('.doc'))
    expect(w.text()).toContain('不支持在线预览')
    expect(w.find('canvas').exists()).toBe(false)
  })
})
