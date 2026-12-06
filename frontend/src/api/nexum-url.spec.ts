import { describe, expect, it } from 'vitest'
import { resolveNexumBaseUrl } from './nexum-url'

describe('resolveNexumBaseUrl', () => {
  it('resolves a bridge path against the current origin', () => {
    expect(resolveNexumBaseUrl('/api/v1/workspaces/7/session/nexum', 'http://localhost:5173'))
      .toBe('http://localhost:5173/api/v1/workspaces/7/session/nexum')
  })

  it('keeps an absolute bridge URL and removes only the trailing slash', () => {
    expect(resolveNexumBaseUrl('https://platform.example.com/api/nexum///', 'http://localhost:5173'))
      .toBe('https://platform.example.com/api/nexum')
  })

  it('rejects a relative bridge path when no browser origin is available', () => {
    expect(() => resolveNexumBaseUrl('/api/nexum', '')).toThrow('NEXUM_BRIDGE_ORIGIN_UNAVAILABLE')
  })

  it('rejects non HTTP(S) bridge URLs', () => {
    expect(() => resolveNexumBaseUrl('javascript:alert(1)', 'http://localhost:5173'))
      .toThrow('NEXUM_BRIDGE_URL_INVALID')
  })

  it('rejects protocol-relative bridge URLs', () => {
    expect(() => resolveNexumBaseUrl('//runtime.internal/api/nexum', 'http://localhost:5173'))
      .toThrow('NEXUM_BRIDGE_URL_INVALID')
  })

  it('rejects an empty bridge URL', () => {
    expect(() => resolveNexumBaseUrl('  ', 'http://localhost:5173'))
      .toThrow('NEXUM_BRIDGE_URL_REQUIRED')
  })
})
