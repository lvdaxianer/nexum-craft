export type PromptReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type PromptPublicationStatus = 'OFFLINE' | 'PUBLIC'

export interface PromptResource {
  id: string
  name: string
  description: string
  tags: string[]
  content?: string
  preview?: string
  version: number
  reviewStatus: PromptReviewStatus
  publicationStatus: PromptPublicationStatus
  enabled: boolean
  lockVersion: number
  reviewComment?: string | null
}

export interface PromptFormInput {
  name: string
  description: string
  tags: string[]
  content: string
}

export interface PromptReviewInput {
  decision: 'APPROVE' | 'REJECT'
  lockVersion: number
  comment?: string
}

export interface PromptLifecycleInput {
  published: boolean
  lockVersion: number
}

export interface PromptListQuery {
  reviewStatus?: PromptReviewStatus
  keyword?: string
  page?: number
  pageSize?: number
}

export interface PromptVersionSummary {
  id: string
  promptId: string
  version: number
  createdAt: string
  current: boolean
}

export interface PromptVersionDetail extends PromptVersionSummary {
  content: string
}

export interface PromptVersionListQuery {
  page?: number
  pageSize?: number
}
