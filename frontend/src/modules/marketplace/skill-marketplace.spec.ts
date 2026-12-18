import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { createPageResult } from '@/api/pagination'
import {
  deleteSkillResourceRequest,
  cancelGlobalSkillResourceRequest,
  listSkillResourcesRequest,
  referenceGlobalSkillResourceRequest,
  reviewSkillResourceRequest,
  setSkillResourceEnabledRequest,
  setSkillResourcePublicationRequest,
  type BackendSkillResource,
  uploadSkillResourceRequest,
} from './api'
import type { SkillResource } from './skill.types'
import { useMarketplaceStore } from './stores/marketplace.store'

const backendSkill: BackendSkillResource = {
  id: '42',
  name: '代码审查助手',
  description: '检查代码质量。',
  tags: '["审查","质量"]',
  originalFilename: 'skill.zip',
  contentType: 'application/zip',
  fileSize: 128,
  sha256: 'abc123',
  version: 3,
  lockVersion: 7,
  reviewStatus: 'APPROVED',
  reviewComment: null,
  reviewedBy: 'admin',
  reviewedAt: '2026-12-05T10:00:00Z',
  enabled: true,
  publicationStatus: 'PUBLIC',
  current: true,
  resourceLockVersion: 7,
}

describe('skill marketplace API', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('queries the reviewed/pending tabs through the backend contract', async () => {
    const request = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [backendSkill],
      page: 1,
      pageSize: 20,
      total: 1,
    })

    const result = await listSkillResourcesRequest({ reviewStatus: 'REVIEWED', keyword: '审查' })

    expect(request).toHaveBeenCalledWith('/skills', {
      query: { reviewStatus: 'REVIEWED', keyword: '审查', page: 1, pageSize: 20 },
    })
    expect(result.items[0]).toMatchObject({
      id: '42',
      tags: ['审查', '质量'],
      version: 3,
      lockVersion: 7,
      reviewStatus: 'APPROVED',
      enabled: true,
      publicationStatus: 'PUBLIC',
    })
  })

  it('uses multipart upload and lock-versioned lifecycle endpoints', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ skills: [backendSkill] })
    const remove = vi.spyOn(apiClient, 'delete').mockResolvedValue(null)
    const file = new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })

    const uploaded = await uploadSkillResourceRequest({ file })
    expect(uploaded).toHaveLength(1)
    expect(uploaded[0]).toMatchObject({ id: '42', tags: ['审查', '质量'] })
    await reviewSkillResourceRequest('42', { decision: 'APPROVE', version: 7 })
    await setSkillResourceEnabledRequest('42', { enabled: false, version: 8 })
    await setSkillResourcePublicationRequest('42', { published: true, version: 9 })
    await deleteSkillResourceRequest('42', 10)

    const form = post.mock.calls[0][1] as FormData
    expect(form.get('name')).toBeNull()
    expect(form.get('description')).toBeNull()
    expect(form.get('tags')).toBeNull()
    expect(form.get('file')).toBe(file)
    expect(post.mock.calls.map(([path]) => path)).toEqual(['/skills', '/skills/42/review', '/skills/42/enabled', '/skills/42/publication'])
    expect(remove).toHaveBeenCalledWith('/skills/42', { query: { version: 10 } })
  })

  it('normalizes a multi-skill batch response into a stable resource list', async () => {
    const second: BackendSkillResource = { ...backendSkill, id: '43', name: '文档审查助手', tags: '["文档"]' }
    vi.spyOn(apiClient, 'post').mockResolvedValue({ skills: [backendSkill, second] })
    const file = new File(['SKILL.md'], 'multi.zip', { type: 'application/zip' })

    const uploaded = await uploadSkillResourceRequest({ file })

    expect(uploaded).toHaveLength(2)
    expect(uploaded.map((skill) => skill.id)).toEqual(['42', '43'])
    expect(uploaded[1]).toMatchObject({ name: '文档审查助手', tags: ['文档'] })
  })

  it('keeps compatibility with legacy single-object and plain-array upload responses', async () => {
    const post = vi.spyOn(apiClient, 'post')
    const file = new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' })

    post.mockResolvedValueOnce(backendSkill)
    const fromSingle = await uploadSkillResourceRequest({ file })
    expect(fromSingle).toHaveLength(1)
    expect(fromSingle[0].id).toBe('42')

    post.mockResolvedValueOnce([backendSkill])
    const fromArray = await uploadSkillResourceRequest({ file })
    expect(fromArray).toHaveLength(1)
    expect(fromArray[0].name).toBe('代码审查助手')
  })

  it('references and cancels a Skill in the Runtime global registry', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue(backendSkill)
    const remove = vi.spyOn(apiClient, 'delete').mockResolvedValue(backendSkill)

    await referenceGlobalSkillResourceRequest('42', { version: 10 })
    await cancelGlobalSkillResourceRequest('42', 11)

    expect(post).toHaveBeenCalledWith('/skills/42/global', { version: 10 })
    expect(remove).toHaveBeenCalledWith('/skills/42/global', { query: { version: 11 } })
  })
})

describe('skill marketplace store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('starts without seed records and loads two independent tabs', async () => {
    const reviewed = createPageResult<SkillResource>([{ ...backendSkill, id: '1', tags: ['审查', '质量'] }], 1, 20)
    const pending = createPageResult<SkillResource>([{ ...backendSkill, id: '2', tags: ['审查', '质量'], reviewStatus: 'PENDING', enabled: false, publicationStatus: 'OFFLINE' }], 1, 20)
    const request = vi.spyOn(await import('./api'), 'listSkillResourcesRequest')
      .mockImplementation(async (query = {}) => query.reviewStatus === 'PENDING' ? pending : reviewed)
    const store = useMarketplaceStore()

    expect(store.skillTabs.reviewed.items).toHaveLength(0)
    expect(store.skillTabs.pending.items).toHaveLength(0)

    await store.loadSkills('REVIEWED')
    await store.loadSkills('PENDING')

    expect(request).toHaveBeenCalledTimes(2)
    expect(store.skillTabs.reviewed.items[0].name).toBe('代码审查助手')
    expect(store.skillTabs.pending.items[0].reviewStatus).toBe('PENDING')
  })

  it('merges batch-uploaded skills by stable id without duplicating existing records', async () => {
    vi.spyOn(await import('./api'), 'listSkillResourcesRequest').mockResolvedValue(createPageResult<SkillResource>([], 1, 20))
    const existing = { ...backendSkill, id: '7', tags: ['审查', '质量'], reviewStatus: 'PENDING' as const, enabled: false, publicationStatus: 'OFFLINE' as const }
    const store = useMarketplaceStore()
    store.skillTabs.pending.items = [{ ...existing }]
    store.skillTabs.pending.total = 1
    const refreshed = { ...existing, name: '代码审查助手 v2', lockVersion: 8, version: 4 }
    const created = { ...backendSkill, id: '8', name: '文档审查助手', tags: ['文档'], reviewStatus: 'PENDING' as const, enabled: false, publicationStatus: 'OFFLINE' as const }
    vi.spyOn(await import('./api'), 'uploadSkillResourceRequest').mockResolvedValue([refreshed, created])

    const records = await store.uploadSkill({ file: new File(['SKILL.md'], 'multi.zip', { type: 'application/zip' }) })

    expect(records).toHaveLength(2)
    const pendingIds = store.skillTabs.pending.items.map((skill) => skill.id)
    expect(pendingIds.filter((id) => id === '7')).toHaveLength(1)
    expect(store.skillTabs.pending.items.find((skill) => skill.id === '7')?.name).toBe('代码审查助手 v2')
    expect(store.skillTabs.pending.items.find((skill) => skill.id === '8')?.name).toBe('文档审查助手')
    expect(store.skillTabs.pending.total).toBe(2)
    expect(store.skillTabs.reviewed.items).toHaveLength(0)
  })

  it('keeps tab totals consistent when a batch upload moves a skill across review tabs', async () => {
    vi.spyOn(await import('./api'), 'listSkillResourcesRequest').mockResolvedValue(createPageResult<SkillResource>([], 1, 20))
    const existing = { ...backendSkill, id: '7', tags: ['审查', '质量'] }
    const store = useMarketplaceStore()
    store.skillTabs.reviewed.items = [{ ...existing }]
    store.skillTabs.reviewed.total = 1
    const moved = { ...existing, tags: ['审查', '质量'], reviewStatus: 'PENDING' as const, enabled: false, publicationStatus: 'OFFLINE' as const }
    vi.spyOn(await import('./api'), 'uploadSkillResourceRequest').mockResolvedValue([moved])

    await store.uploadSkill({ file: new File(['SKILL.md'], 'multi.zip', { type: 'application/zip' }) })

    expect(store.skillTabs.reviewed.items).toHaveLength(0)
    expect(store.skillTabs.reviewed.total).toBe(0)
    expect(store.skillTabs.pending.items.map((skill) => skill.id)).toEqual(['7'])
    expect(store.skillTabs.pending.total).toBe(1)
  })
})
