import { describe, expect, it } from 'vitest'
import {
  closeSessionDrawer,
  computeWarmKeepAliveMax,
  createSessionCacheState,
  isHotSlotVisible,
  openSessionInCache,
  pinSessionToHot,
  resolveActiveWarmKey,
  unpinSessionFromHot,
} from './chat-cache-manager'

describe('chat cache placement pure functions', () => {
  it('puts first two sessions in hot cache and later sessions into warm KeepAlive without evicting hot DOM', () => {
    let state = createSessionCacheState()
    state = openSessionInCache(state, 'k1')
    state = openSessionInCache(state, 'k2')
    state = openSessionInCache(state, 'k3')

    expect(state.hotTargetKeys).toEqual(['k1', 'k2'])
    expect(state.activeTargetKey).toBe('k3')
    expect(state.drawerOpen).toBe(true)
    expect(resolveActiveWarmKey(state)).toBe('k3')
    expect(isHotSlotVisible(state, 'k1')).toBe(false)
    expect(isHotSlotVisible(state, 'k3')).toBe(false)

    state = openSessionInCache(state, 'k2')
    expect(resolveActiveWarmKey(state)).toBeNull()
    expect(isHotSlotVisible(state, 'k2')).toBe(true)
  })

  it('keeps hot instances resident across drawer close while deactivating warm slot', () => {
    let state = openSessionInCache(createSessionCacheState(), 'hot-1')
    state = openSessionInCache(state, 'warm-3')
    const closed = closeSessionDrawer(state)

    expect(closed.drawerOpen).toBe(false)
    expect(closed.activeTargetKey).toBeNull()
    expect(closed.hotTargetKeys).toEqual(state.hotTargetKeys)
    expect(resolveActiveWarmKey(closed)).toBeNull()
    expect(isHotSlotVisible(closed, 'hot-1')).toBe(false)
  })

  it('pins a warm target into hot list trimming tail to two and unpins back into warm slot', () => {
    let state = createSessionCacheState()
    for (const key of ['k1', 'k2', 'k3']) state = openSessionInCache(state, key)

    state = pinSessionToHot(state, 'k3')
    expect(state.hotTargetKeys).toEqual(['k3', 'k1'])
    expect(resolveActiveWarmKey(state)).toBeNull()

    state = unpinSessionFromHot(state, 'k3')
    expect(state.hotTargetKeys).toEqual(['k1'])
    expect(state.activeTargetKey).toBe('k3')
    expect(resolveActiveWarmKey(state)).toBe('k3')
  })

  it('computes KeepAlive max as remaining budget so total wrappers never exceed cache limit', () => {
    expect(computeWarmKeepAliveMax(10, 2)).toBe(8)
    expect(computeWarmKeepAliveMax(2, 2)).toBe(1)
    expect(computeWarmKeepAliveMax(6, 1)).toBe(5)
  })
})
