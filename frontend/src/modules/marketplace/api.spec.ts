import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { addSkillToPersonalLibraryRequest, createModelRequest, deleteMcpResourceRequest, deleteModelRequest, getSkillVersionContentUrl, listMcpResourcesRequest, listModelsRequest, listPersonalSkillsRequest, listSkillVersionsRequest, probeModelRequest, removeSkillFromPersonalLibraryRequest, reviewMcpResourceRequest, setCurrentSkillVersionRequest, setMcpResourceEnabledRequest, setModelEnabledRequest, updateModelRequest, uploadMcpResourceRequest, uploadPersonalSkillResourceRequest } from './api'
import { getPromptVersionRequest, listPromptVersionsRequest } from './prompt-api'
import type { ModelFormValues } from './stores/marketplace.store'

const modelInput: ModelFormValues = {
  name: 'Vision Explore',
  provider: 'company-gateway',
  accessUrl: 'http://localhost:9000/v1',
  apiKey: 'test-api-key',
  model: 'vision-explore',
  type: 'multimodal',
  contextWindow: 65536,
  maxOutputTokens: 32768,
  capabilities: ['text-input', 'image-input'],
  description: '用于多模态探索。',
  enabled: true,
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

  it('allows multiple models of the same type without default metadata', async () => {
    const first = await createModelRequest(modelInput)
    const second = await createModelRequest({ ...modelInput, name: 'Vision Explore 2', model: 'vision-explore-2' })

    expect(first.type).toBe('multimodal')
    expect(second.type).toBe('multimodal')
    expect(Object.hasOwn(first, 'isDefault')).toBe(false)
    expect(Object.hasOwn(second, 'isDefault')).toBe(false)
    const multimodalModels = await listModelsRequest({ type: 'multimodal' })
    expect(multimodalModels.items.filter((model) => model.type === 'multimodal')).toHaveLength(3)
    expect(multimodalModels.items.every((model) => !Object.hasOwn(model, 'isDefault'))).toBe(true)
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

describe('marketplace MCP API', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('runs the upload, review, enablement, and delete lifecycle through real routes', async () => {
    const uploaded = await uploadMcpResourceRequest(new File(['{"transport":"http"}'], 'weather.json', { type: 'application/json' }))
    expect(uploaded.status).toBe('PENDING')

    const pending = await listMcpResourcesRequest({ status: 'PENDING' })
    const created = pending.items.find((item) => item.id === uploaded.id)
    expect(created?.name).toBe('weather')

    const approved = await reviewMcpResourceRequest(uploaded.id, { decision: 'APPROVE', resourceLockVersion: uploaded.resourceLockVersion })
    expect(approved).toMatchObject({ status: 'APPROVED', enabled: true })

    const disabled = await setMcpResourceEnabledRequest(uploaded.id, { enabled: false, resourceLockVersion: approved.resourceLockVersion })
    expect(disabled).toMatchObject({ status: 'DISABLED', enabled: false })

    await deleteMcpResourceRequest(uploaded.id, disabled.resourceLockVersion)
    const afterDelete = await listMcpResourcesRequest({ keyword: 'weather' })
    expect(afterDelete.items.some((item) => item.id === uploaded.id)).toBe(false)
  })
})

describe('marketplace Skill version API', () => {
  it('normalizes version history and sends exact version routes', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{ id: 101, skillId: 7, name: '代码审查助手', description: 'v2', originalFilename: 'review.zip', contentType: 'application/zip', fileSize: 20, sha256: 'sha-v2', version: 2, lockVersion: 3, reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null, current: false }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
    })
    const versions = await listSkillVersionsRequest('7')

    expect(versions.items[0]).toMatchObject({ id: '101', skillId: '7', version: 2, current: false })
    expect(get).toHaveBeenCalledWith('/skills/7/versions', { query: { page: 1, pageSize: 20 } })
    get.mockRestore()
  })

  it('switches the explicitly approved version through the normal API', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ id: 7, name: '代码审查助手', version: 2 })

    await setCurrentSkillVersionRequest('7', 2, { version: 9 })

    expect(post).toHaveBeenCalledWith('/skills/7/versions/2/current', { version: 9 })
    post.mockRestore()
  })

  it('builds an exact version download URL', () => {
    expect(getSkillVersionContentUrl('skill/7', 2)).toBe('/api/v1/skills/skill%2F7/versions/2/content')
  })
})

describe('personal Skill API', () => {
  it('uses the personal library routes and normalizes personal markers', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue([
      { id: 7, name: '我的审查', description: '', tags: '[]', originalFilename: 'review.zip', contentType: 'application/zip', fileSize: 20, sha256: 'sha', version: 2, lockVersion: 3, reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'alice', reviewedAt: null, enabled: true, publicationStatus: 'OFFLINE', current: true, resourceLockVersion: 3, globalReferenced: false, personal: true },
    ])
    const skills = await listPersonalSkillsRequest()
    expect(skills[0]).toMatchObject({ id: '7', personal: true, tags: [] })
    expect(get).toHaveBeenCalledWith('/skills/mine')
    get.mockRestore()
  })

  it('uploads and changes public membership through personal routes', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ skills: [] })
    const put = vi.spyOn(apiClient, 'put').mockResolvedValue(null)
    const del = vi.spyOn(apiClient, 'delete').mockResolvedValue(null)
    const file = new File(['zip'], 'my-skill.zip', { type: 'application/zip' })

    await uploadPersonalSkillResourceRequest({ file })
    await addSkillToPersonalLibraryRequest('skill/7')
    await removeSkillFromPersonalLibraryRequest('skill/7')

    expect(post).toHaveBeenCalledWith('/skills/mine', expect.any(FormData))
    expect(put).toHaveBeenCalledWith('/skills/mine/skill%2F7', undefined)
    expect(del).toHaveBeenCalledWith('/skills/mine/skill%2F7')
    post.mockRestore()
    put.mockRestore()
    del.mockRestore()
  })
})

describe('marketplace Prompt version API', () => {
  it('normalizes version history and uses exact list/detail routes', async () => {
    const get = vi.spyOn(apiClient, 'get')
      .mockResolvedValueOnce({
        items: [{ id: 101, promptId: 7, version: 2, createdAt: '2026-12-11T10:00:00Z', current: true }],
        page: 2,
        pageSize: 5,
        total: 6,
        totalPages: 2,
      })
      .mockResolvedValueOnce({ id: 100, promptId: 7, version: 1, createdAt: '2026-12-10T10:00:00Z', current: false, content: '旧版本正文' })

    const versions = await listPromptVersionsRequest('prompt/7', { page: 2, pageSize: 5 })
    const detail = await getPromptVersionRequest('prompt/7', 1)

    expect(versions.items[0]).toMatchObject({ id: '101', promptId: '7', version: 2, current: true })
    expect(detail).toMatchObject({ id: '100', promptId: '7', version: 1, content: '旧版本正文' })
    expect(get).toHaveBeenNthCalledWith(1, '/prompts/prompt%2F7/versions', { query: { page: 2, pageSize: 5 } })
    expect(get).toHaveBeenNthCalledWith(2, '/prompts/prompt%2F7/versions/1')
    get.mockRestore()
  })
})
