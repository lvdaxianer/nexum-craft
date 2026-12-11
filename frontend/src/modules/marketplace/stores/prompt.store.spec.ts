import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as promptApi from '../prompt-api'
import { usePromptStore } from './prompt.store'

const versions = [
  { id: 'version-2', promptId: 'prompt-1', version: 2, createdAt: '2026-12-11T10:00:00Z', current: true },
  { id: 'version-1', promptId: 'prompt-1', version: 1, createdAt: '2026-12-10T10:00:00Z', current: false },
]

describe('prompt version history store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('loads a version list and a read-only version detail by Prompt ID', async () => {
    vi.spyOn(promptApi, 'listPromptVersionsRequest').mockResolvedValue({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    vi.spyOn(promptApi, 'getPromptVersionRequest').mockResolvedValue({ ...versions[1], content: '旧版本正文' })

    const store = usePromptStore()
    await store.loadPromptVersions('prompt-1')
    expect(store.versionStates['prompt-1'].items).toEqual(versions)
    expect(store.versionStates['prompt-1'].total).toBe(2)

    await store.loadPromptVersion('prompt-1', 1)
    expect(store.versionStates['prompt-1'].detail).toMatchObject({ version: 1, content: '旧版本正文' })
    expect(store.versionStates['prompt-1'].detailLoading).toBe(false)
  })

  it('keeps version history errors recoverable without clearing the Prompt context', async () => {
    vi.spyOn(promptApi, 'listPromptVersionsRequest').mockRejectedValue(new Error('版本列表加载失败'))

    const store = usePromptStore()
    await store.loadPromptVersions('prompt-1')

    expect(store.versionStates['prompt-1'].error).toBe('版本列表加载失败')
    expect(store.versionStates['prompt-1']).toBeDefined()
  })
})
