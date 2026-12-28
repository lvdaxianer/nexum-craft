export type ScenarioTemplateReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type ScenarioTemplatePublicationStatus = 'OFFLINE' | 'PUBLIC'

export interface ScenarioTemplateSkillSnapshot {
  id: string
  name: string
  version: number
}

export interface ScenarioTemplateResource {
  id: string
  name: string
  icon: string
  description: string
  promptId: string
  promptVersion: number
  promptSnapshot: string
  skills: ScenarioTemplateSkillSnapshot[]
  skillCount?: number
  reviewStatus: ScenarioTemplateReviewStatus
  publicationStatus: ScenarioTemplatePublicationStatus
  enabled: boolean
  lockVersion: number
  available: boolean
  unavailableReason?: string | null
  publishedVersion: number
}

export interface ScenarioTemplateFormInput {
  name: string
  icon: string
  description: string
  promptId: string
  skillIds: string[]
}

export interface ScenarioTemplateReviewInput {
  decision: 'APPROVE' | 'REJECT'
  lockVersion: number
  comment?: string
}

export interface ScenarioTemplateLifecycleInput {
  published: boolean
  lockVersion: number
}

export interface ScenarioTemplateVersionSummary {
  version: number
  name: string
  promptVersion: number
  skillCount: number
  contentHash: string
  publishedBy: string
  publishedAt: string
  current: boolean
}

export interface ScenarioTemplateVersionListQuery {
  page?: number
  pageSize?: number
}

export interface ScenarioTemplateVersionSkillSnapshot {
  skillId: string
  skillVersion: number
  skillName: string
  objectKey: string
  sortOrder: number
}

export interface ScenarioTemplateVersionDetail extends ScenarioTemplateVersionSummary {
  icon: string
  description: string
  promptId: string
  promptVersionId: string
  promptContent: string
  skills: ScenarioTemplateVersionSkillSnapshot[]
}
