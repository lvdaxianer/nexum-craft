import { describe, expect, it, vi } from 'vitest'
import { createDeliveryApi } from './delivery.api'

describe('delivery api contract', () => {
  it('uses the backend round and artifact endpoints', async () => {
    const client = {
      get: vi.fn().mockResolvedValue({}),
      post: vi.fn().mockResolvedValue({}),
    } as any
    const api = createDeliveryApi(client)

    await api.create('workspace-1', '需求', '正文')
    await api.snapshot(8)
    await api.latest('workspace-1')
    await api.generate(8, 'prd', '# PRD')
    await api.review(8, 'prd', 1, true, '通过')
    await api.runTests(8)
    await api.deploy(8)
    await api.bindNexumSession(8, 'session-1')

    expect(client.post).toHaveBeenNthCalledWith(
      1,
      '/workspaces/workspace-1/deliveries',
      { title: '需求', content: '正文' },
    )
    expect(client.post).toHaveBeenNthCalledWith(5, '/deliveries/8/deployment/run')
    expect(client.get).toHaveBeenNthCalledWith(1, '/deliveries/8')
    expect(client.get).toHaveBeenNthCalledWith(2, '/workspaces/workspace-1/deliveries/latest')
    expect(client.post).toHaveBeenNthCalledWith(6,
      '/deliveries/8/nexum-session',
      { sessionId: 'session-1' },
    )
  })
})
