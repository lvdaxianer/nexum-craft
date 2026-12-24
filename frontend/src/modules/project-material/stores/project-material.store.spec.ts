import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useProjectMaterialStore } from './project-material.store'

describe('project material store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('loads project-scoped materials and opens a markdown draft', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')

    await expect(store.load()).resolves.toBe(true)
    expect(store.items).toHaveLength(2)
    await store.open(store.items[0].id)

    expect(store.selected?.projectId).toBe('project-nexum')
    expect(store.selected?.content).toContain('#')
  })

  it('ignores stale list responses when a newer search wins', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    mockApiControl.setDelay(20)
    const first = store.load({ keyword: '上下文' })
    const second = store.load({ keyword: 'API' })

    await Promise.all([first, second])
    expect(store.keyword).toBe('API')
    expect(store.items).toHaveLength(1)
    expect(store.items[0].title).toBe('接口约定')
  })
})
