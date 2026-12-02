import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useCodingStore } from './coding.store'

describe('coding store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('exposes saving and failed states, then returns to saved after retry', async () => {
    vi.useFakeTimers()
    const store = useCodingStore()
    store.selectFile('file-app')
    store.updateFileContent('file-app', 'SAVE_FAILED')

    const failedRequest = store.saveFile()
    expect(store.activeFile?.saveStatus).toBe('saving')
    await vi.advanceTimersByTimeAsync(260)
    await failedRequest
    expect(store.activeFile?.saveStatus).toBe('failed')

    store.updateFileContent('file-app', 'const ready = true')
    const retryRequest = store.saveFile()
    expect(store.activeFile?.saveStatus).toBe('saving')
    await vi.advanceTimersByTimeAsync(260)
    await retryRequest
    expect(store.activeFile?.saveStatus).toBe('saved')
    vi.useRealTimers()
  })

  it('prevents duplicate terminal runs and appends the completed output', async () => {
    vi.useFakeTimers()
    const store = useCodingStore()

    const firstRun = store.runTerminal('pnpm test')
    const duplicateRun = store.runTerminal('pnpm lint')
    expect(store.terminalStatus).toBe('running')
    await vi.advanceTimersByTimeAsync(300)
    await Promise.all([firstRun, duplicateRun])

    expect(store.terminalStatus).toBe('success')
    expect(store.terminalState.at(-1)?.content).toContain('命令执行完成')
    expect(store.terminalState.filter((line) => line.type === 'command')).toHaveLength(2)
    vi.useRealTimers()
  })
})
