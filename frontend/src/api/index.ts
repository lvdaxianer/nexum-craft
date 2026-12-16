import { ApiClient } from './client'
import { HttpApiTransport } from './http-transport'
import { mockApiTransport } from './mock-api'

export * from './client'
export * from './http-transport'
export * from './response'

const isTestRuntime = Boolean(import.meta.env.VITEST) || import.meta.env.MODE === 'test'
export type ApiMode = 'mock' | 'http'

export function resolveApiMode(options: { isTestRuntime: boolean; requestedMode?: string }): ApiMode {
  return options.isTestRuntime ? 'mock' : 'http'
}

export const apiMode = resolveApiMode({
  isTestRuntime,
  requestedMode: import.meta.env.VITE_API_MODE,
})
export const isHttpApiMode = apiMode === 'http'

const transport = isHttpApiMode
  ? new HttpApiTransport(import.meta.env.VITE_API_BASE_URL || '/api/v1')
  : mockApiTransport

export const apiClient = new ApiClient(transport)
