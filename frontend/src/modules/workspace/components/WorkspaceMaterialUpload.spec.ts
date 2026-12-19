import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import WorkspaceMaterialUpload from './WorkspaceMaterialUpload.vue'

describe('WorkspaceMaterialUpload', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    window.localStorage.clear()
  })

  function mountUpload() {
    return mount(WorkspaceMaterialUpload, {
      props: { workspaceId: 'workspace-main' },
      global: { plugins: [createPinia()] },
    })
  }

  it('accepts arbitrary file types including markdown, text, pdf, image and zip into the upload queue', async () => {
    const wrapper = mountUpload()
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const files = [
      new File(['需求正文'], '原始需求.md', { type: 'text/markdown' }),
      new File(['接口内容'], '接口.txt', { type: 'text/plain' }),
      new File(['%PDF-1.4'], '需求说明.pdf', { type: 'application/pdf' }),
      new File(['png-bytes'], '架构图.png', { type: 'image/png' }),
      new File(['zip-bytes'], '参考资料.zip', { type: 'application/zip' }),
    ]
    Object.defineProperty(input.element, 'files', { value: files })

    await input.trigger('change')
    expect(wrapper.text()).toContain('待上传 5 个文件')

    await wrapper.get('[data-testid="material-upload-submit"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))

    expect(wrapper.text()).toContain('原始需求.md')
    expect(wrapper.text()).toContain('接口.txt')
    expect(wrapper.text()).toContain('需求说明.pdf')
    expect(wrapper.text()).toContain('架构图.png')
    expect(wrapper.text()).toContain('参考资料.zip')
    expect(wrapper.emitted('uploaded')).toBeTruthy()
    expect(wrapper.find('[data-testid="material-upload-submit"]').exists()).toBe(false)
  })

  it('keeps failed files actionable and retries only the failed file', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mountUpload()
    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.method === 'GET' && request.path === '/workspaces/workspace-main/materials')).toBe(true))
    await vi.waitFor(() => expect(wrapper.findAll('.material-status')).toHaveLength(0))
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['需求正文'], '失败后重试.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })
    mockApiControl.failNext('/workspaces/workspace-main/materials', new ApiError(503, 'NETWORK_ERROR', '上传服务暂时不可用'))

    await input.trigger('change')
    await wrapper.get('[data-testid="material-upload-submit"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('上传服务暂时不可用'))
    expect(wrapper.findAll('[data-testid="material-retry-失败后重试.md"]')).toHaveLength(1)

    await wrapper.get('[data-testid="material-retry-失败后重试.md"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))
    const materialRequests = requestSpy.mock.calls.filter(([request]) => request.path === '/workspaces/workspace-main/materials')
    expect(materialRequests).toHaveLength(3)
    expect((materialRequests.at(-1)?.[0].body as FormData).getAll('files')).toHaveLength(1)
  })

  it('disables the batch submit action while a slow upload is in flight', async () => {
    mockApiControl.setDelay(80)
    const wrapper = mountUpload()
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['慢请求'], '慢请求.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })
    await input.trigger('change')

    const submit = wrapper.get('[data-testid="material-upload-submit"]')
    await submit.trigger('click')
    expect(wrapper.get('[data-testid="material-upload-submit"]').attributes('disabled')).toBeDefined()
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))
  })
})
