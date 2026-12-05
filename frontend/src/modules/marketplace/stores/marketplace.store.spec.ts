import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useMarketplaceStore, type ModelFormValues } from './marketplace.store'

const multimodalModel: ModelFormValues = {
  name: 'Vision Explore',
  provider: 'company-gateway',
  accessUrl: 'http://localhost:9000/v1',
  apiKey: 'test-api-key',
  model: 'vision-explore',
  type: 'multimodal',
  contextWindow: 65536,
  capabilities: ['text-input', 'image-input'],
  description: '用于多模态探索。',
  enabled: true,
}

describe('marketplace model store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('allows multiple models of the same type and lifecycle changes', async () => {
    const store = useMarketplaceStore()
    const first = await store.createModel(multimodalModel)
    const second = await store.createModel({ ...multimodalModel, name: 'Vision Explore 2', model: 'vision-explore-2' })

    expect(first.type).toBe(second.type)
    expect(Object.hasOwn(first, 'isDefault')).toBe(false)
    expect(Object.hasOwn(second, 'isDefault')).toBe(false)
    await store.setModelEnabled(first.id, false)
    expect(store.findModel(first.id)?.enabled).toBe(false)
    await store.removeModel(second.id)
    expect(store.findModel(second.id)).toBeUndefined()
  })

  it('creates, updates, and removes a model', async () => {
    const store = useMarketplaceStore()
    const created = await store.createModel(multimodalModel)

    const updated = await store.updateModel(created.id, { ...multimodalModel, name: 'Vision Explore Updated' })
    expect(updated.name).toBe('Vision Explore Updated')

    await store.removeModel(created.id)
    expect(store.findModel(created.id)).toBeUndefined()
  })

  it('rejects a duplicate model identifier', async () => {
    const store = useMarketplaceStore()

    await expect(store.createModel({ ...multimodalModel, model: 'NEXUM-CODE-PRO' })).rejects.toThrow('模型标识已存在')
  })

  it('does not let an older model list response erase a completed create', async () => {
    const store = useMarketplaceStore()
    mockApiControl.setDelay(30)
    const loading = store.loadModels()
    mockApiControl.setDelay(0)

    const created = await store.createModel(multimodalModel)
    await loading

    expect(store.findModel(created.id)?.name).toBe(multimodalModel.name)
  })

  it('stores the latest probe result on the model card record', async () => {
    const store = useMarketplaceStore()
    const created = await store.createModel(multimodalModel)

    const probed = await store.probeModel(created.id)

    expect(probed.probeStatus).toBe('success')
    expect(store.findModel(created.id)?.probeLatencyMs).toBe(128)
  })
})
