import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { createModelRequest, deleteModelRequest, listModelsRequest, probeModelRequest, setModelDefaultRequest, setModelEnabledRequest, updateModelRequest } from './api'
import type { ModelFormValues } from './stores/marketplace.store'

const modelInput: ModelFormValues = {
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

describe('marketplace model API', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('supports model CRUD through the shared API client', async () => {
    const created = await createModelRequest(modelInput)
    expect(created.model).toBe('vision-explore')

    const updated = await updateModelRequest(created.id, { ...modelInput, name: 'Vision Explore Updated' })
    expect(updated.name).toBe('Vision Explore Updated')

    const page = await listModelsRequest({ keyword: 'vision-explore' })
    expect(page.items.map((model) => model.id)).toContain(created.id)

    await deleteModelRequest(created.id)
    const afterDelete = await listModelsRequest({ keyword: 'vision-explore' })
    expect(afterDelete.items).toHaveLength(0)
  })

  it('rotates defaults only within the same model type', async () => {
    const created = await createModelRequest({ ...modelInput, isDefault: true })
    const switched = await setModelDefaultRequest(created.id)
    expect(switched.isDefault).toBe(true)

    const textModels = await listModelsRequest({ type: 'text-generation' })
    const multimodalModels = await listModelsRequest({ type: 'multimodal' })
    expect(textModels.items.find((model) => model.id === 'model-nexum')?.isDefault).toBe(true)
    expect(multimodalModels.items.find((model) => model.id === created.id)?.isDefault).toBe(true)
  })

  it('updates enablement through the same API contract', async () => {
    const created = await createModelRequest(modelInput)
    const disabled = await setModelEnabledRequest(created.id, false)
    expect(disabled.enabled).toBe(false)
  })

  it('returns probe status and authoritative latency', async () => {
    const created = await createModelRequest(modelInput)
    const probed = await probeModelRequest(created.id)

    expect(probed.probeStatus).toBe('success')
    expect(probed.probeLatencyMs).toBe(128)
    expect(probed.apiKeyConfigured).toBe(true)
    expect(probed.apiKeyMasked).toBe('••••••••-key')
  })
})
