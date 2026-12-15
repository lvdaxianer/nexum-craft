import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { WorkspaceVersionListResponse, WorkspaceVersionSummary } from '../api'
import WorkspaceVersionTimeline from './WorkspaceVersionTimeline.vue'

const api = vi.hoisted(() => ({
  listWorkspaceVersionsRequest: vi.fn(),
  createWorkspaceVersionRequest: vi.fn(),
  deleteWorkspaceVersionRequest: vi.fn(),
  restoreWorkspaceVersionRequest: vi.fn(),
}))

vi.mock('../api', () => api)

function version(overrides: Partial<WorkspaceVersionSummary> = {}): WorkspaceVersionSummary {
  return {
    id: overrides.id || 'version-v1',
    scopeDir: 'references',
    kind: 'baseline',
    versionNo: 1,
    label: '创建时基线',
    fileCount: 2,
    totalBytes: 128,
    manifestHash: 'hash-v1',
    createdBy: 'system',
    createdAt: '2026-12-06T10:00:00Z',
    ...overrides,
  }
}

describe('WorkspaceVersionTimeline', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.listWorkspaceVersionsRequest.mockResolvedValue({
      items: [
        version({ id: 'version-v3', kind: 'manual', versionNo: 3, label: '交付前检查' }),
        version({ id: 'version-v1' }),
      ],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
    } satisfies WorkspaceVersionListResponse)
    api.createWorkspaceVersionRequest.mockResolvedValue(version({ id: 'version-v4', kind: 'manual', versionNo: 4, label: '发布前快照' }))
    api.deleteWorkspaceVersionRequest.mockResolvedValue({ deleted: true })
    api.restoreWorkspaceVersionRequest.mockResolvedValue({
      restoredVersionId: 'version-v1',
      scopeDir: 'references',
      snapshotVersionId: 'version-v3',
      overwrittenFileCount: 1,
      overwrittenBytes: 64,
      queuedChangeCount: 1,
      checkpointScheduled: true,
      restoredAt: '2026-12-06T10:05:00Z',
    })
  })

  it('renders LIVE, paginated versions and protects the baseline from deletion', async () => {
    const wrapper = mount(WorkspaceVersionTimeline, {
      props: { workspaceId: 'workspace-main' },
      global: {
        stubs: {
          WorkspaceDiffPanel: { template: '<div data-testid="diff-panel" />' },
        },
      },
    })

    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-version-list"]').exists()).toBe(true))

    expect(wrapper.get('[data-testid="workspace-version-live"]').text()).toContain('LIVE')
    expect(wrapper.get('[data-testid="workspace-version-v3"]').text()).toContain('v3')
    expect(wrapper.get('[data-testid="workspace-version-v1"]').text()).toContain('基线')
    expect(wrapper.get('[data-testid="workspace-version-v1-delete"]').attributes('disabled')).toBeDefined()
    expect(wrapper.get('[data-testid="workspace-version-page-meta"]').text()).toContain('2/5')
    expect(wrapper.find('.workspace-version-timeline__back').exists()).toBe(true)
  })

  it('hides page navigation when embedded in a right-side drawer', async () => {
    const wrapper = mount(WorkspaceVersionTimeline, {
      props: { workspaceId: 'workspace-main', embedded: true },
      global: { stubs: { RouterLink: true, WorkspaceDiffPanel: true } },
    })

    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-version-list"]').exists()).toBe(true))

    expect(wrapper.find('.workspace-version-timeline__back').exists()).toBe(false)
  })

  it('keeps the label on create failure and submits after retry', async () => {
    api.createWorkspaceVersionRequest.mockRejectedValueOnce(new Error('版本数量已达到上限'))
    const wrapper = mount(WorkspaceVersionTimeline, {
      props: { workspaceId: 'workspace-main' },
      global: { stubs: { WorkspaceDiffPanel: true } },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-version-list"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-version-create"]').trigger('click')
    await wrapper.get('[data-testid="workspace-version-label"]').setValue('发布前快照')
    await wrapper.get('[data-testid="workspace-version-create-submit"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('版本数量已达到上限'))
    expect((wrapper.get('[data-testid="workspace-version-label"]').element as HTMLInputElement).value).toBe('发布前快照')

    await wrapper.get('[data-testid="workspace-version-create-submit"]').trigger('click')
    await vi.waitFor(() => expect(api.createWorkspaceVersionRequest).toHaveBeenCalledTimes(2))
  })

  it('requires explicit confirmation for restore and sends snapshotCurrent by default', async () => {
    const wrapper = mount(WorkspaceVersionTimeline, {
      props: { workspaceId: 'workspace-main' },
      global: { stubs: { WorkspaceDiffPanel: true } },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-version-list"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-version-v1-restore"]').trigger('click')
    expect(wrapper.get('[data-testid="workspace-version-restore-dialog"]').text()).toContain('先为当前状态生成版本')
    expect((wrapper.get('[data-testid="workspace-version-snapshot-current"]').element as HTMLInputElement).checked).toBe(true)
    await wrapper.get('[data-testid="workspace-version-restore-submit"]').trigger('click')

    expect(api.restoreWorkspaceVersionRequest).toHaveBeenCalledWith('workspace-main', 'version-v1', { snapshotCurrent: true })
  })
})
