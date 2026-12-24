import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { downloadProjectMaterialRequest, listProjectMaterialsRequest, uploadProjectMaterialRequest } from './api'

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

  it('uses the configured API base when downloading a material', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(new Blob(['内容']), {
      status: 200,
      headers: { 'Content-Disposition': "attachment; filename*=UTF-8''%E8%A7%84%E5%88%99.md" },
    }))

    const result = await downloadProjectMaterialRequest('project-nexum', 'material-overview')

    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/projects/project-nexum/materials/material-overview/download', expect.objectContaining({ credentials: 'include' }))
    expect(result.filename).toBe('规则.md')
    fetchSpy.mockRestore()
  })
})
