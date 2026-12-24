import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import * as materialApi from '../api'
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
    expect(store.items.length).toBeGreaterThanOrEqual(5)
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

  it('keeps retryable error state and supports deprecate/restore lifecycle', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    mockApiControl.failNext('/projects/project-nexum/materials', new ApiError(503, 'MATERIAL_UNAVAILABLE', '资料服务暂不可用'))

    await expect(store.load()).resolves.toBe(false)
    expect(store.error).toContain('资料服务暂不可用')
    await expect(store.load()).resolves.toBe(true)

    const material = store.items[0]
    await store.deprecate(material.id, material.version)
    await store.load({ includeDeprecated: true })
    expect(store.items.find((item) => item.id === material.id)?.status).toBe('DEPRECATED')
    const deprecated = store.items.find((item) => item.id === material.id)
    if (!deprecated) throw new Error('资料未找到')
    await store.restore(deprecated.id, deprecated.version)
    expect(store.items.some((item) => item.id === material.id && item.status === 'ACTIVE')).toBe(true)
  })

  it('merges unchanged list rows by id and reuses references without replacing array on refresh', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    await store.load()
    const arrayRef = store.items
    const firstRef = store.items[0]

    await store.load({ page: 1 })

    expect(store.items).toBe(arrayRef)
    expect(store.items[0]).toBe(firstRef)
  })

  it('updates only the matching list row after save without reloading the list', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    await store.load()
    const target = store.items.find((item) => item.title === '项目上下文说明')!
    await store.open(target.id)
    const arrayRef = store.items
    const listRequests = vi.spyOn(materialApi, 'listProjectMaterialsRequest')
    const putSpy = vi.spyOn(materialApi, 'updateProjectMaterialRequest')
    const version = store.selected!.version

    await store.save(target.id, { title: target.title, content: '# 新正文', groupName: target.groupName, tags: target.tags, aiSearchable: true, version })

    expect(store.items).toBe(arrayRef)
    expect(store.items.find((item) => item.id === target.id)?.version).toBe(version + 1)
    expect(listRequests).not.toHaveBeenCalled()
    listRequests.mockRestore()
    putSpy.mockRestore()
  })

  it('merges lifecycle changes locally when filter membership is unchanged', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    await store.load({ includeDeprecated: true })
    const target = store.items[0]
    const listSpy = vi.spyOn(materialApi, 'listProjectMaterialsRequest')

    await store.deprecate(target.id, target.version)

    expect(store.items.find((item) => item.id === target.id)?.status).toBe('DEPRECATED')
    expect(listSpy).not.toHaveBeenCalled()
    listSpy.mockRestore()
  })

  it('ignores stale detail responses when a newer open wins', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    await store.load()
    const [firstId, secondId] = [store.items[0].id, store.items[1].id]
    const resolvers = new Map<string, (value: materialApi.ProjectMaterial) => void>()
    const spy = vi.spyOn(materialApi, 'getProjectMaterialRequest').mockImplementation((_projectId, id) => new Promise((resolve) => { resolvers.set(id, resolve) }))

    const firstOpen = store.open(firstId)
    const secondOpen = store.open(secondId)
    const base: materialApi.ProjectMaterial = { ...store.items[1], createdAt: store.items[1].updatedAt, content: 'second' }
    resolvers.get(secondId)!(base)
    await secondOpen
    resolvers.get(firstId)!({ ...store.items[0], createdAt: store.items[0].updatedAt, id: firstId, content: 'stale first' })
    await firstOpen

    expect(store.selected?.id).toBe(secondId)
    spy.mockRestore()
  })

  it('deduplicates concurrent detail loads for the same material id', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    await store.load()
    const targetId = store.items[0].id
    const spy = vi.spyOn(materialApi, 'getProjectMaterialRequest')

    const [first, second] = await Promise.all([store.open(targetId), store.open(targetId)])

    expect(first?.id).toBe(targetId)
    expect(second?.id).toBe(targetId)
    expect(spy.mock.calls.filter(([, id]) => id === targetId)).toHaveLength(1)
    spy.mockRestore()
  })

  it('tracks permission denied and passes server-side kind and group filters', async () => {
    const store = useProjectMaterialStore()
    store.reset('project-nexum')
    mockApiControl.failNext('/projects/project-nexum/materials', new ApiError(403, 'FORBIDDEN', '无权限'))
    await expect(store.load()).resolves.toBe(false)
    expect(store.permissionDenied).toBe(true)

    const transportSpy = vi.spyOn(mockApiTransport, 'request')
    await expect(store.load({ kind: 'pdf', groupName: '报销', page: 1 })).resolves.toBe(true)
    expect(store.permissionDenied).toBe(false)
    expect(transportSpy.mock.calls.at(-1)?.[0].query).toMatchObject({ kind: 'pdf', groupName: '报销' })
  })
})
