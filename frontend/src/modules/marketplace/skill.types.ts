export type SkillReviewTab = 'REVIEWED' | 'PENDING'
export type SkillReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type SkillPublicationStatus = 'OFFLINE' | 'PUBLIC'
export type SkillReviewDecision = 'APPROVE' | 'REJECT'

export interface SkillResource {
  id: string
  name: string
  description: string
  tags: string[]
  originalFilename: string
  contentType: string
  fileSize: number
  sha256: string
  version: number
  lockVersion: number
  reviewStatus: SkillReviewStatus
  reviewComment: string | null
  reviewedBy: string | null
  reviewedAt: string | null
  enabled: boolean
  publicationStatus: SkillPublicationStatus
}

export interface SkillListQuery {
  reviewStatus?: SkillReviewTab
  keyword?: string
  page?: number
  pageSize?: number
}

export interface SkillUploadInput {
  name: string
  description: string
  tags: string[]
  file: File
}

export interface SkillReviewInput {
  decision: SkillReviewDecision
  comment?: string
  version: number
}

export interface SkillEnabledInput {
  enabled: boolean
  version: number
}

export interface SkillPublicationInput {
  published: boolean
  version: number
}
