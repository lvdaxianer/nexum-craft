import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { CodingWorkspaceResponse } from '../api'

vi.mock('@/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/api')>()),
  isHttpApiMode: true,
}))

vi.mock('../api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api')>()),
  getCodingWorkspace: vi.fn(),
  getWorkspaceFile: vi.fn(),
}))

import { getCodingWorkspace, getWorkspaceFile } from '../api'
import { useCodingStore } from './coding.store'

const metadata: CodingWorkspaceResponse = {
  files: [
    { id: 'file-readme', name: 'README.md', path: 'README.md', kind: 'file', language: 'markdown', saveStatus: 'saved' },
    { id: 'file-app', name: 'App.vue', path: 'src/App.vue', kind: 'file', language: 'vue', saveStatus: 'saved' },
  ],
  terminalLines: [],
  diffLines: [],
}

describe('coding store in HTTP mode', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    vi.mocked(getCodingWorkspace).mockResolvedValue(metadata)
  })

  it('loads only the active file content after the metadata tree is returned', async () => {
    vi.mocked(getWorkspaceFile).mockResolvedValue({
      ...metadata.files[0], content: '# lazy\n', saveStatus: 'saved',
    })

    const store = useCodingStore()
    await store.loadWorkspace('workspace-1')

    expect(getCodingWorkspace).toHaveBeenCalledWith('workspace-1')
    expect(getWorkspaceFile).toHaveBeenCalledTimes(1)
    expect(getWorkspaceFile).toHaveBeenCalledWith('workspace-1', 'file-readme')
    expect(store.activeFile?.content).toBe('# lazy\n')
    expect(store.fileState.find((file) => file.id === 'file-app')?.content).toBeUndefined()
  })

  it('fetches a newly selected file once and reuses its cached content', async () => {
    vi.mocked(getWorkspaceFile)
      .mockResolvedValueOnce({ ...metadata.files[0], content: '# first\n', saveStatus: 'saved' })
      .mockResolvedValueOnce({ ...metadata.files[1], content: '<main />\n', saveStatus: 'saved' })

    const store = useCodingStore()
    await store.loadWorkspace('workspace-1')
    await store.selectFile('file-app')
    await store.selectFile('file-app')

    expect(getWorkspaceFile).toHaveBeenCalledTimes(2)
    expect(store.activeFile?.content).toBe('<main />\n')
  })

  it('keeps an unsaved draft while refreshing metadata', async () => {
    vi.mocked(getWorkspaceFile).mockResolvedValue({
      ...metadata.files[0], content: '# first\n', saveStatus: 'saved',
    })

    const store = useCodingStore()
    await store.loadWorkspace('workspace-1')
    store.updateFileContent('file-app', '<main>draft</main>\n')
    await store.refreshFiles()

    expect(store.fileState.find((file) => file.id === 'file-app')).toMatchObject({
      content: '<main>draft</main>\n',
      saveStatus: 'unsaved',
    })
  })
})
