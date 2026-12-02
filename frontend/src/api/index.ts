import { ApiClient } from './client'
import { mockApiTransport } from './mock-api'

export * from './client'
export const apiClient = new ApiClient(mockApiTransport)
