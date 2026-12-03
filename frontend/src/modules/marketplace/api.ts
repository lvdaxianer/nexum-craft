import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { ModelFormValues, ModelRecord, ModelType } from './stores/marketplace.store'

interface BackendModelRecord extends Omit<ModelRecord, 'id'> {
  id: number | string
}

interface ModelListQuery {
  keyword?: string
  type?: ModelType
  enabled?: boolean
  page?: number
  pageSize?: number
}

function normalizeModel(model: BackendModelRecord): ModelRecord {
  return { ...model, id: String(model.id) }
}

function normalizePage(response: PageResult<BackendModelRecord>): PageResult<ModelRecord> {
  return { ...response, items: response.items.map(normalizeModel) }
}

/**
 * 查询平台模型目录。
 *
 * @param query 查询条件
 * @return 模型分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function listModelsRequest(query: ModelListQuery = {}): Promise<PageResult<ModelRecord>> {
  return apiClient.get<PageResult<BackendModelRecord>>('/models', {
    query: { ...query, page: query.page ?? 1, pageSize: query.pageSize ?? 100 },
  }).then(normalizePage)
}

/**
 * 创建平台模型。
 *
 * @param input 模型表单数据
 * @return 创建后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function createModelRequest(input: ModelFormValues): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord, ModelFormValues>('/models', input).then(normalizeModel)
}

/**
 * 更新平台模型。
 *
 * @param id 模型标识
 * @param input 模型表单数据
 * @return 更新后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function updateModelRequest(id: string, input: ModelFormValues): Promise<ModelRecord> {
  return apiClient.put<BackendModelRecord, ModelFormValues>(`/models/${id}`, input).then(normalizeModel)
}

/**
 * 删除平台模型。
 *
 * @param id 模型标识
 * @return 删除完成 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function deleteModelRequest(id: string): Promise<null> {
  return apiClient.delete<null>(`/models/${id}`)
}

/**
 * 设置模型为同类型默认模型。
 *
 * @param id 模型标识
 * @return 更新后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function setModelDefaultRequest(id: string): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord>(`/models/${id}/default`).then(normalizeModel)
}

/**
 * 更新模型启用状态。
 *
 * @param id 模型标识
 * @param enabled 是否启用
 * @return 更新后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function setModelEnabledRequest(id: string, enabled: boolean): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord, { enabled: boolean }>(`/models/${id}/enabled`, { enabled }).then(normalizeModel)
}

/**
 * 探测模型连接，并返回后端实测耗时。
 *
 * @param id 模型标识
 * @return 探测后的模型记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function probeModelRequest(id: string): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord>(`/models/${id}/probe`).then(normalizeModel)
}
