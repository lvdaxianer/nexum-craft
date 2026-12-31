export type McpTransport = 'HTTP' | 'STDIO'
export type McpReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED'
export type McpReviewDecision = 'APPROVE' | 'REJECT'

export interface McpResource {
  id: string
  name: string
  description: string
  transport: McpTransport
  status: McpReviewStatus
  currentVersion: number
  resourceLockVersion: number
  enabled: boolean
  reviewComment: string | null
  createdAt: string
  updatedAt: string
}

export interface McpListQuery {
  status?: McpReviewStatus
  keyword?: string
  page?: number
  pageSize?: number
}

export interface McpReviewInput {
  decision: McpReviewDecision
  comment?: string
  resourceLockVersion: number
}

export interface McpEnabledInput {
  enabled: boolean
  resourceLockVersion: number
}
