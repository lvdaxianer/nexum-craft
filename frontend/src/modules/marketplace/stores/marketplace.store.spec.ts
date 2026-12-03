import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { useMarketplaceStore, type ModelFormValues } from './marketplace.store'

const multimodalModel: ModelFormValues = {
  name: 'Vision Explore',
  provider: '公司统一模型网关',
  model: 'vision-explore',
  type: 'multimodal',
  contextWindow: 65536,
  capabilities: ['文本输入', '图片输入'],
  description: '用于多模态探索。',
  enabled: true,
  isDefault: false,
}

describe('marketplace model store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('keeps defaults independent for text and multimodal models', () => {
    const store = useMarketplaceStore()
    const created = store.createModel(multimodalModel)

    store.setModelDefault(created.id)

    expect(store.findModel('model-nexum')?.isDefault).toBe(true)
    expect(store.findModel(created.id)?.isDefault).toBe(true)
  })

  it('rejects disabling the current default model', () => {
    const store = useMarketplaceStore()

    expect(() => store.setModelEnabled('model-nexum', false)).toThrow('请先设置新的默认模型')
  })

  it('creates, updates, and removes a non-default model', () => {
    const store = useMarketplaceStore()
    const created = store.createModel(multimodalModel)

    const updated = store.updateModel(created.id, { ...multimodalModel, name: 'Vision Explore Updated' })
    expect(updated.name).toBe('Vision Explore Updated')

    store.removeModel(created.id)
    expect(store.findModel(created.id)).toBeUndefined()
  })

  it('rejects using a disabled model as the default', () => {
    const store = useMarketplaceStore()
    const created = store.createModel({ ...multimodalModel, enabled: false })

    expect(() => store.setModelDefault(created.id)).toThrow('请先启用模型后再设置默认')
  })

  it('rejects a duplicate model identifier', () => {
    const store = useMarketplaceStore()

    expect(() => store.createModel({ ...multimodalModel, model: 'NEXUM-CODE-PRO' })).toThrow('模型标识已存在')
  })
})
