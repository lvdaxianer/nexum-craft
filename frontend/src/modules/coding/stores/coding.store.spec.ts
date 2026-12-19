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

})
