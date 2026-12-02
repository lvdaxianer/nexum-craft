import { ApiClient } from './client'
import { HttpApiTransport } from './http-transport'
import { mockApiTransport } from './mock-api'

export * from './client'
export * from './http-transport'

const transport = import.meta.env.VITE_API_MODE === 'http'
  ? new HttpApiTransport(import.meta.env.VITE_API_BASE_URL || '/api/v1')
  : mockApiTransport

export const apiClient = new ApiClient(transport)
