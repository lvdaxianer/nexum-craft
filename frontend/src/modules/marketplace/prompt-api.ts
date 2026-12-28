import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { PromptFormInput, PromptLifecycleInput, PromptListQuery, PromptResource, PromptReviewInput, PromptVersionDetail, PromptVersionListQuery, PromptVersionSummary } from './prompt.types'

interface BackendPromptResource extends Omit<PromptResource, 'id'> {
  id: string
}

interface BackendPromptVersionSummary extends Omit<PromptVersionSummary, 'id' | 'promptId'> {
  id: string | number
  promptId: string | number
}

interface BackendPromptVersionDetail extends Omit<PromptVersionDetail, 'id' | 'promptId'> {
  id: string | number
  promptId: string | number
}

type BackendPromptCard = Omit<BackendPromptResource, 'content'> & { preview: string }

function normalizePrompt(prompt: BackendPromptResource): PromptResource {
  return { ...prompt, id: String(prompt.id), tags: Array.isArray(prompt.tags) ? prompt.tags : [] }
}

function normalizePage(response: PageResult<BackendPromptResource>): PageResult<PromptResource> {
  return { ...response, items: response.items.map(normalizePrompt) }
}

function normalizePromptVersionSummary(version: BackendPromptVersionSummary): PromptVersionSummary {
  return { ...version, id: String(version.id), promptId: String(version.promptId) }
}

function normalizePromptVersionDetail(version: BackendPromptVersionDetail): PromptVersionDetail {
  return { ...version, id: String(version.id), promptId: String(version.promptId) }
}

function normalizePromptVersionPage(response: PageResult<BackendPromptVersionSummary>): PageResult<PromptVersionSummary> {
  return { ...response, items: response.items.map(normalizePromptVersionSummary) }
}

export function listPromptResourcesRequest(query: PromptListQuery = {}): Promise<PageResult<PromptResource>> {
  return apiClient.get<PageResult<BackendPromptCard>>('/prompts', {
    query: { ...query, page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then((response) => normalizePage({ ...response, items: response.items.map((prompt) => ({ ...prompt, content: '' })) }))
}

export function listPromptVersionsRequest(id: string, query: PromptVersionListQuery = {}): Promise<PageResult<PromptVersionSummary>> {
  return apiClient.get<PageResult<BackendPromptVersionSummary>>(`/prompts/${encodeURIComponent(id)}/versions`, {
    query: { page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then(normalizePromptVersionPage)
}

export function getPromptVersionRequest(id: string, version: number): Promise<PromptVersionDetail> {
  return apiClient.get<BackendPromptVersionDetail>(`/prompts/${encodeURIComponent(id)}/versions/${version}`).then(normalizePromptVersionDetail)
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
