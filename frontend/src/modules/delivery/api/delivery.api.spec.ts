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
    await api.generate(8, 'prd', '# PRD')
    await api.review(8, 'prd', 1, true, '通过')
    await api.runTests(8)
    await api.deploy(8)

    expect(client.post).toHaveBeenNthCalledWith(
      1,
      '/workspaces/workspace-1/deliveries',
      { title: '需求', content: '正文' },
    )
    expect(client.post).toHaveBeenLastCalledWith('/deliveries/8/deployment/run')
  })
})
