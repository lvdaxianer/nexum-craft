import { describe, expect, it, vi } from 'vitest'
import { mockApiTransport } from '@/api/mock-api'
import { listWorkspaceMaterialsRequest, uploadWorkspaceMaterialsRequest } from './api'

describe('workspace material API', () => {
  it('reads material records and sends every selected file as multipart files', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const files = [
      new File(['需求'], '需求.md', { type: 'text/markdown' }),
      new File(['接口'], '接口.txt', { type: 'text/plain' }),
    ]

    await listWorkspaceMaterialsRequest('workspace-main')
    await uploadWorkspaceMaterialsRequest('workspace-main', files)

    expect(requestSpy.mock.calls[0][0]).toMatchObject({
      method: 'GET',
      path: '/workspaces/workspace-main/materials',
    })
    const uploadRequest = requestSpy.mock.calls[1][0]
    expect(uploadRequest).toMatchObject({
      method: 'POST',
      path: '/workspaces/workspace-main/materials',
    })
    expect(uploadRequest.body).toBeInstanceOf(FormData)
    expect((uploadRequest.body as FormData).getAll('files')).toHaveLength(2)
  })
})
