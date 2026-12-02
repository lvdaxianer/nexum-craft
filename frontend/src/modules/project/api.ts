import { apiClient } from '@/api'
import type { ProjectRecord } from './stores/project.store'

export type ProjectInput = Pick<ProjectRecord, 'name' | 'description' | 'type' | 'source'>

/**
 * 获取项目列表。
 * @return 项目列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listProjectsRequest(): Promise<ProjectRecord[]> {
  return apiClient.get<ProjectRecord[]>('/projects')
}

/**
 * 创建项目。
 * @param input 项目资料
 * @return 新项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createProjectRequest(input: ProjectInput): Promise<ProjectRecord> {
  return apiClient.post<ProjectRecord, ProjectInput>('/projects', input)
}
