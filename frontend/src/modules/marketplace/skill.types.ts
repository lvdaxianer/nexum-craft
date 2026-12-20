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
  current: boolean
  resourceLockVersion: number
  /** Runtime Global Registry 引用状态；旧接口响应可能没有该字段。 */
  globalReferenced?: boolean
  /** 个人库资源由 /skills/mine 返回；公共广场资源为 false 或缺省。 */
  personal?: boolean
}

export interface SkillVersion {
  id: string
  skillId: string
  name: string
  description: string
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
  current: boolean
}

export interface SkillListQuery {
  reviewStatus?: SkillReviewTab
  keyword?: string
  page?: number
  pageSize?: number
}

export interface SkillUploadInput {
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

export interface SkillVersionListQuery {
  page?: number
  pageSize?: number
}

export interface SkillCurrentVersionInput {
  version: number
}

export interface SkillGlobalReferenceInput {
  version: number
}
