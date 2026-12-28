import { mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import WorkspaceDiffPanel from './WorkspaceDiffPanel.vue'

const api = vi.hoisted(() => ({
  getWorkspaceDiffRequest: vi.fn(),
  getWorkspaceDiffFileRequest: vi.fn(),
}))

vi.mock('../api', () => api)

function deferred<T>() {
  let resolve!: (value: T) => void
  let reject!: (error: unknown) => void
  const promise = new Promise<T>((nextResolve, nextReject) => {
    resolve = nextResolve
    reject = nextReject
  })
  return { promise, resolve, reject }
}

describe('WorkspaceDiffPanel', () => {
  it('keeps only the newest diff response and renders file/content details', async () => {
    const firstResponse = { items: [{ path: 'old.md', changeType: 'modified', addLines: 0, delLines: 0, sizeFrom: 10, sizeTo: 12, binary: false, truncated: false, contentDeferred: true }], page: 0, size: 50, totalElements: 1, totalPages: 1 }
    const secondResponse = { items: [{ path: 'new.md', changeType: 'added', addLines: 0, delLines: 0, sizeFrom: 0, sizeTo: 30, binary: false, truncated: false, contentDeferred: true }], page: 0, size: 50, totalElements: 1, totalPages: 1 }
    const first = deferred<typeof firstResponse>()
    const second = deferred<typeof secondResponse>()
    api.getWorkspaceDiffRequest.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    api.getWorkspaceDiffFileRequest.mockResolvedValue({ path: 'new.md', fromContent: '', toContent: '# New', truncated: false, binary: false, sizeFrom: 0, sizeTo: 5, addLines: 1, delLines: 0 })

    const wrapper = mount(WorkspaceDiffPanel, {
      props: { workspaceId: 'workspace-main', scopeDir: 'references', versions: [] },
      global: { stubs: { DiffViewer: { template: '<div data-testid="diff-viewer" />' } } },
    })

    await wrapper.get('[data-testid="workspace-diff-to"]').setValue('v1')
    second.resolve(secondResponse)
    await vi.waitFor(() => expect(wrapper.get('[data-testid="workspace-diff-files"]').text()).toContain('new.md'))
    first.resolve(firstResponse)
    await new Promise((resolve) => window.setTimeout(resolve, 20))

    expect(wrapper.get('[data-testid="workspace-diff-files"]').text()).not.toContain('old.md')
    await wrapper.get('[data-testid="workspace-diff-file-new.md"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="diff-viewer"]').exists()).toBe(true))
    expect(api.getWorkspaceDiffRequest.mock.calls[1][1]).toMatchObject({ to: 'v1', signal: expect.any(AbortSignal) })
  })
})
