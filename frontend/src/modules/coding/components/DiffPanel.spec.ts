import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as workspaceApi from '@/modules/workspace/api'
import { useCodingStore } from '../stores/coding.store'
import DiffPanel from './DiffPanel.vue'

vi.mock('@/modules/workspace/api', () => ({
  getWorkspaceDiffRequest: vi.fn(),
  getWorkspaceDiffFileRequest: vi.fn(),
  listWorkspaceVersionsRequest: vi.fn(),
}))

vi.mock('@/components/diff/DiffViewer.vue', () => ({
  default: { props: ['input'], template: '<div data-testid="diff-viewer">{{ JSON.stringify(input) }}</div>' },
}))

describe('DiffPanel', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    vi.mocked(workspaceApi.listWorkspaceVersionsRequest).mockResolvedValue({
      items: [{ id: 'ver-1', scopeDir: 'git' as never, kind: 'manual', versionNo: 3, label: '基线', fileCount: 1, totalBytes: 10, manifestHash: 'h', createdBy: 'u', createdAt: '2026-12-19' }],
      page: 0, size: 20, totalElements: 1, totalPages: 1,
    })
    vi.mocked(workspaceApi.getWorkspaceDiffRequest).mockResolvedValue({
      items: [{ path: 'nexum-ai-test/b.js', changeType: 'added', addLines: 2, delLines: 0, sizeFrom: 0, sizeTo: 40, binary: false, truncated: false }],
      page: 0, size: 100, totalElements: 1, totalPages: 1,
    })
    vi.mocked(workspaceApi.getWorkspaceDiffFileRequest).mockResolvedValue({
      path: 'nexum-ai-test/b.js', fromContent: 'const a = 1;\n', toContent: 'const a = 100;\nconsole.log(a);\n',
      truncated: false, binary: false, sizeFrom: 12, sizeTo: 34, addLines: 2, delLines: 1,
    })
  })

  it('按当前文件所在目录请求基线版本与当前副本的差异并传入完整新旧内容', async () => {
    const store = useCodingStore()
    store.selectFile('file-ai-index')
    store.updateFileContent('file-ai-index', '')
    store.fileState = [
      { id: 'b-js', name: 'b.js', path: 'git/nexum-ai-test/b.js', kind: 'file', content: "const a = '100';", saveStatus: 'saved' },
    ]
    store.selectFile('b-js')

    const wrapper = mount(DiffPanel, { props: { workspaceId: 'ws-1' } })
    await flushPromises()

    expect(workspaceApi.getWorkspaceDiffRequest).toHaveBeenCalledWith('ws-1', expect.objectContaining({ scopeDir: 'git', from: 'v3', to: 'current' }))
    expect(workspaceApi.getWorkspaceDiffFileRequest).toHaveBeenCalledWith('ws-1', expect.objectContaining({ scopeDir: 'git', path: 'nexum-ai-test/b.js' }))
    expect(wrapper.get('[data-testid="diff-viewer"]').text()).toContain('const a = 100')
    expect(wrapper.get('[data-testid="diff-viewer"]').text()).toContain('git/nexum-ai-test/b.js')
  })
})
