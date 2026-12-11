import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { PromptFormInput, PromptLifecycleInput, PromptListQuery, PromptResource, PromptReviewInput } from './prompt.types'

interface BackendPromptResource extends Omit<PromptResource, 'id'> {
  id: string
}

function normalizePrompt(prompt: BackendPromptResource): PromptResource {
  return { ...prompt, id: String(prompt.id), tags: Array.isArray(prompt.tags) ? prompt.tags : [] }
}

function normalizePage(response: PageResult<BackendPromptResource>): PageResult<PromptResource> {
  return { ...response, items: response.items.map(normalizePrompt) }
}

export function listPromptResourcesRequest(query: PromptListQuery = {}): Promise<PageResult<PromptResource>> {
  return apiClient.get<PageResult<BackendPromptResource>>('/prompts', {
    query: { ...query, page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then(normalizePage)
}

export function createPromptResourceRequest(input: PromptFormInput): Promise<PromptResource> {
  return apiClient.post<BackendPromptResource, PromptFormInput>('/prompts', input).then(normalizePrompt)
}

export function updatePromptResourceRequest(id: string, input: PromptFormInput): Promise<PromptResource> {
  return apiClient.put<BackendPromptResource, PromptFormInput>(`/prompts/${encodeURIComponent(id)}`, input).then(normalizePrompt)
}

export function reviewPromptResourceRequest(id: string, input: PromptReviewInput): Promise<PromptResource> {
  return apiClient.post<BackendPromptResource, PromptReviewInput>(`/prompts/${encodeURIComponent(id)}/review`, input).then(normalizePrompt)
}

export function setPromptResourceEnabledRequest(id: string, input: PromptLifecycleInput): Promise<PromptResource> {
  return apiClient.post<BackendPromptResource, PromptLifecycleInput>(`/prompts/${encodeURIComponent(id)}/enabled`, input).then(normalizePrompt)
}

export function setPromptResourcePublicationRequest(id: string, input: PromptLifecycleInput): Promise<PromptResource> {
  return apiClient.post<BackendPromptResource, PromptLifecycleInput>(`/prompts/${encodeURIComponent(id)}/publication`, input).then(normalizePrompt)
}

export function deletePromptResourceRequest(id: string, lockVersion: number): Promise<null> {
  return apiClient.delete<null>(`/prompts/${encodeURIComponent(id)}`, { query: { lockVersion } })
}
