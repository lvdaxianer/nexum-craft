import { ApiClient } from './client'
import { HttpApiTransport } from './http-transport'
import { mockApiTransport } from './mock-api'

export * from './client'
export * from './http-transport'

export const apiMode = import.meta.env.VITE_API_MODE
  || (import.meta.env.MODE === 'development' ? 'http' : 'mock')
export const isHttpApiMode = apiMode === 'http'

const transport = isHttpApiMode
  ? new HttpApiTransport(import.meta.env.VITE_API_BASE_URL || '/api/v1')
  : mockApiTransport

export const apiClient = new ApiClient(transport)
