import { beforeEach, describe, expect, it } from 'vitest'
import {
  clampDockPosition,
  clearStoredDockPosition,
  defaultDockPosition,
  readStoredDockPosition,
  writeStoredDockPosition,
} from './dock-position'
import { CARD_POSITION_STORAGE_KEY } from './constants'

describe('dock-position helpers', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })

  it('clamps coordinates inside viewport margins and handles oversized card fallback', () => {
    expect(clampDockPosition({ x: -50, y: 9999 }, 300, 200, 1280, 800)).toEqual({ x: 8, y: 592 })
    expect(clampDockPosition({ x: 100, y: 100 }, 300, 200, 1280, 800)).toEqual({ x: 100, y: 100 })
    expect(defaultDockPosition(300, 200, 1280, 800)).toEqual({ x: 964, y: 584 })
  })

  it('persists, reads and clears position and tolerates corrupted payloads', () => {
    expect(readStoredDockPosition(window.localStorage)).toBeUndefined()
    writeStoredDockPosition(window.localStorage, { x: 120, y: 240 })
    expect(readStoredDockPosition(window.localStorage)).toEqual({ x: 120, y: 240 })

    window.localStorage.setItem(CARD_POSITION_STORAGE_KEY, '{bad json')
    expect(readStoredDockPosition(window.localStorage)).toBeUndefined()

    window.localStorage.setItem(CARD_POSITION_STORAGE_KEY, JSON.stringify({ x: '10', y: 20 }))
    expect(readStoredDockPosition(window.localStorage)).toBeUndefined()

    writeStoredDockPosition(window.localStorage, { x: 50, y: 60 })
    clearStoredDockPosition(window.localStorage)
    expect(window.localStorage.getItem(CARD_POSITION_STORAGE_KEY)).toBeNull()
  })
})
