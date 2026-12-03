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
  isDefault: false,
}

describe('marketplace model store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps defaults independent for text and multimodal models', async () => {
    const store = useMarketplaceStore()
    const created = await store.createModel(multimodalModel)

    await store.setModelDefault(created.id)

    expect(store.findModel('model-nexum')?.isDefault).toBe(true)
    expect(store.findModel(created.id)?.isDefault).toBe(true)
  })

  it('rejects disabling the current default model', async () => {
    const store = useMarketplaceStore()

    await expect(store.setModelEnabled('model-nexum', false)).rejects.toThrow('请先设置新的默认模型')
  })

  it('creates, updates, and removes a non-default model', async () => {
    const store = useMarketplaceStore()
    const created = await store.createModel(multimodalModel)

    const updated = await store.updateModel(created.id, { ...multimodalModel, name: 'Vision Explore Updated' })
    expect(updated.name).toBe('Vision Explore Updated')

    await store.removeModel(created.id)
    expect(store.findModel(created.id)).toBeUndefined()
  })

  it('rejects using a disabled model as the default', async () => {
    const store = useMarketplaceStore()
    const created = await store.createModel({ ...multimodalModel, enabled: false })

    await expect(store.setModelDefault(created.id)).rejects.toThrow('请先启用模型后再设置默认')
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
