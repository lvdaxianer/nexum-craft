import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { downloadProjectMaterialRequest, listProjectMaterialsRequest, parseDownloadFilename, uploadProjectMaterialRequest } from './api'

describe('project material API', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps the project id in list requests', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const result = await listProjectMaterialsRequest('project-nexum', { keyword: 'API', page: 1 })

    expect(result.items).toHaveLength(1)
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/projects/project-nexum/materials',
    }))
  })

  it('uses multipart form data for text uploads', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    await uploadProjectMaterialRequest('project-nexum', new File(['# 上传'], '上传.md', { type: 'text/markdown' }), '需求', ['上下文'])

    expect(requestSpy.mock.calls[0][0]).toMatchObject({ method: 'POST', path: '/projects/project-nexum/materials' })
    expect(requestSpy.mock.calls[0][0].body).toBeInstanceOf(FormData)
  })

  it('returns mock material blobs in mock mode without calling network fetch', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch')
    const result = await downloadProjectMaterialRequest('project-nexum', 'material-expense-pdf')

    expect(fetchSpy).not.toHaveBeenCalled()
    expect(result.filename).toBe('12月份费用报销.pdf')
    expect((await result.blob.text()).slice(0, 8)).toBe('%PDF-1.4')
    fetchSpy.mockRestore()
  })

  it('parses both RFC5987 and plain quoted download filenames', () => {
    expect(parseDownloadFilename("attachment; filename*=UTF-8''%E8%A7%84%E5%88%99.md")).toBe('规则.md')
    expect(parseDownloadFilename('attachment; filename="report.pdf"')).toBe('report.pdf')
    expect(parseDownloadFilename(null, 'fallback.bin')).toBe('fallback.bin')
  })

  it('passes server-side groupName and kind query parameters', async () => {
    const result = await listProjectMaterialsRequest('project-nexum', { kind: 'pdf', groupName: '报销', page: 1, pageSize: 10 })
    expect(result.items.every((item) => item.contentType === 'application/pdf' && item.groupName === '报销')).toBe(true)
  })
})
