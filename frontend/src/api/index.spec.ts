import { describe, expect, it } from 'vitest'
import { apiMode, isHttpApiMode, resolveApiMode } from './index'

describe('API 运行模式', () => {
  it('Vitest 环境使用 Mock transport，供单元测试隔离后端', () => {
    expect(apiMode).toBe('mock')
    expect(isHttpApiMode).toBe(false)
  })

  it('浏览器环境即使传入 mock 也必须使用真实 HTTP transport', () => {
    expect(resolveApiMode({ isTestRuntime: false, requestedMode: 'mock' })).toBe('http')
    expect(resolveApiMode({ isTestRuntime: false, requestedMode: 'http' })).toBe('http')
  })

  it('只有测试环境允许选择 Mock transport', () => {
    expect(resolveApiMode({ isTestRuntime: true, requestedMode: 'http' })).toBe('mock')
    expect(resolveApiMode({ isTestRuntime: true, requestedMode: 'mock' })).toBe('mock')
  })
})
