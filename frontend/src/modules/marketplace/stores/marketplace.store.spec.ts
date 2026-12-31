import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useMarketplaceStore, type ModelFormValues } from './marketplace.store'
import * as marketplaceApi from '../api'
import type { SkillResource, SkillVersion } from '../skill.types'

const versionedSkill: SkillResource = {
  id: '7', name: '代码审查助手', description: 'v2', tags: [], originalFilename: 'review.zip',
  contentType: 'application/zip', fileSize: 20, sha256: 'sha-v2', version: 2, lockVersion: 9,
  reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null,
  enabled: true, publicationStatus: 'PUBLIC', current: true, resourceLockVersion: 9,
}

const versionHistory: SkillVersion[] = [{
  id: '101', skillId: '7', name: '代码审查助手', description: 'v1', originalFilename: 'review-v1.zip',
  contentType: 'application/zip', fileSize: 18, sha256: 'sha-v1', version: 1, lockVersion: 2,
  reviewStatus: 'APPROVED', reviewComment: null, reviewedBy: 'admin', reviewedAt: null, current: false,
}]

const multimodalModel: ModelFormValues = {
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

  it('rejects an output capacity larger than the context window', async () => {
    const store = useMarketplaceStore()

    await expect(store.createModel({ ...multimodalModel, maxOutputTokens: 65537 })).rejects.toThrow('最大输出 token 数不能超过上下文长度')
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

describe('marketplace MCP store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('loads MCPs and merges approval by stable resource ID', async () => {
    const store = useMarketplaceStore()
    await store.loadMcps()
    const pending = store.mcpState.find((item) => item.status === 'PENDING')
    expect(pending).toBeDefined()

    await store.reviewMcp(pending!.id, { decision: 'APPROVE', resourceLockVersion: pending!.resourceLockVersion })
    expect(store.mcpState.filter((item) => item.id === pending!.id)).toHaveLength(1)
    expect(store.findMcp(pending!.id)).toMatchObject({ status: 'APPROVED', enabled: true })
  })

  it('prevents duplicate MCP uploads while the first one is pending', async () => {
    const store = useMarketplaceStore()
    let resolveUpload: (value: Awaited<ReturnType<typeof marketplaceApi.uploadMcpResourceRequest>>) => void = () => {}
    vi.spyOn(marketplaceApi, 'uploadMcpResourceRequest').mockImplementation(() => new Promise((resolve) => { resolveUpload = resolve }))
    const file = new File(['{}'], 'duplicate.json', { type: 'application/json' })
    const first = store.uploadMcp(file)

    await expect(store.uploadMcp(file)).rejects.toThrow('MCP 正在上传')
    resolveUpload({ id: 'mcp-uploaded', name: 'duplicate', description: '', transport: 'HTTP', status: 'PENDING', currentVersion: 1, resourceLockVersion: 0, enabled: false, reviewComment: null, createdAt: '', updatedAt: '' })
    await first
    expect(store.findMcp('mcp-uploaded')).toBeDefined()
  })
})

describe('marketplace Skill version store', () => {
  it('loads personal Skills and exposes upload or marketplace membership states', async () => {
    const personal = { ...versionedSkill, id: 'personal-1', personal: true, version: 3 }
    const publicSkill = { ...versionedSkill, id: 'public-1', personal: false }
    vi.spyOn(marketplaceApi, 'listPersonalSkillsRequest').mockResolvedValue([personal])
    vi.spyOn(marketplaceApi, 'uploadPersonalSkillResourceRequest').mockResolvedValue([publicSkill])
    vi.spyOn(marketplaceApi, 'addSkillToPersonalLibraryRequest').mockResolvedValue()
    vi.spyOn(marketplaceApi, 'removeSkillFromPersonalLibraryRequest').mockResolvedValue()
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [publicSkill], page: 1, pageSize: 20, total: 1, totalPages: 1 })

    const store = useMarketplaceStore()
    await store.loadPersonalSkills()
    expect(store.personalSkills[0]).toMatchObject({ id: 'personal-1', personal: true, version: 3 })
    expect(store.personalSyncState).toBe('unknown')

    await store.uploadPersonalSkill({ file: new File(['zip'], 'skill.zip', { type: 'application/zip' }) })
    expect(store.personalSyncState).toBe('stale')
    await store.loadSkills('REVIEWED')
    await store.addSkillToPersonalLibrary('public-1')
    expect(store.isSkillInPersonalLibrary('public-1')).toBe(true)
    await store.removeSkillFromPersonalLibrary('public-1')
    expect(store.isSkillInPersonalLibrary('public-1')).toBe(false)
  })

  it('keeps one representative Skill per tab when the API returns duplicate versions', async () => {
    const first = { ...versionedSkill, version: 1, current: false }
    const current = { ...versionedSkill, version: 2, current: true }
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [first, current], page: 1, pageSize: 20, total: 2, totalPages: 1 })

    const store = useMarketplaceStore()
    await store.loadSkills('REVIEWED')

    expect(store.skillTabs.reviewed.items).toHaveLength(1)
    expect(store.skillTabs.reviewed.items[0].version).toBe(2)
    expect(store.skillTabs.reviewed.total).toBe(1)
  })

  it('keeps the latest pending version for one logical Skill', async () => {
    const pendingV2 = { ...versionedSkill, version: 2, current: false, reviewStatus: 'PENDING' as const }
    const pendingV3 = { ...versionedSkill, version: 3, current: false, reviewStatus: 'PENDING' as const }
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [pendingV2, pendingV3], page: 1, pageSize: 20, total: 2, totalPages: 1 })

    const store = useMarketplaceStore()
    await store.loadSkills('PENDING')

    expect(store.skillTabs.pending.items).toHaveLength(1)
    expect(store.skillTabs.pending.items[0].version).toBe(3)
    expect(store.skillTabs.pending.total).toBe(1)
  })

  it('loads version history and updates the current logical projection explicitly', async () => {
    vi.spyOn(marketplaceApi, 'listSkillVersionsRequest').mockResolvedValue({ items: versionHistory, page: 1, pageSize: 20, total: 1, totalPages: 1 })
    vi.spyOn(marketplaceApi, 'setCurrentSkillVersionRequest').mockResolvedValue(versionedSkill)
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [versionedSkill], page: 1, pageSize: 20, total: 1, totalPages: 1 })

    const store = useMarketplaceStore()
    await store.loadSkillVersions('7')
    expect(store.skillVersions['7'].items[0].version).toBe(1)

    const switched = await store.setSkillCurrentVersion('7', 1, 9)
    expect(switched.current).toBe(true)
    expect(store.findSkill('7')?.version).toBe(2)
  })

  it('deletes a Skill with the logical resource lock version', async () => {
    const disabledSkill = {
      ...versionedSkill,
      enabled: false,
      publicationStatus: 'OFFLINE' as const,
      lockVersion: 2,
      resourceLockVersion: 9,
    }
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({ items: [disabledSkill], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const remove = vi.spyOn(marketplaceApi, 'deleteSkillResourceRequest').mockResolvedValue(null)

    const store = useMarketplaceStore()
    await store.loadSkills('REVIEWED')
    await store.removeSkill('7')

    expect(remove).toHaveBeenCalledWith('7', 9)
    expect(store.findSkill('7')).toBeUndefined()
  })

  it('updates the global Runtime reference state through explicit actions', async () => {
    const referenced = { ...versionedSkill, globalReferenced: true }
    const cancelled = { ...versionedSkill, globalReferenced: false }
    vi.spyOn(marketplaceApi, 'referenceGlobalSkillResourceRequest').mockResolvedValue(referenced)
    vi.spyOn(marketplaceApi, 'cancelGlobalSkillResourceRequest').mockResolvedValue(cancelled)

    const store = useMarketplaceStore()
    await store.referenceSkillGlobally('7', { version: 9 })
    expect(store.findSkill('7')?.globalReferenced).toBe(true)

    await store.cancelSkillGlobalReference('7', 10)
    expect(store.findSkill('7')?.globalReferenced).toBe(false)
  })
})
