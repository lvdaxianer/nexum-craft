import { ApiError, type ApiRequest, type ApiTransport } from './client'
import { createApiSuccessResponse, isApiSuccessResponse, unwrapApiSuccessResponse } from './response'
import { createCoreHandlers, createMockDatabase, getMockMaterialFile, type MockDatabase } from '@/mock/handlers/core.handlers'
import { buildMockMaterialDownload } from '@/mock/material-binaries'

const DEFAULT_DELAY_MS = 220
let database: MockDatabase = createMockDatabase()
let delayMs = DEFAULT_DELAY_MS
let requestGeneration = 0
const failures = new Map<string, ApiError>()
const handlers = createCoreHandlers()

/**
 * 模拟网络等待。
 * @param milliseconds 等待毫秒数
 * @return 等待完成 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function wait(milliseconds: number) {
  return new Promise((resolve) => window.setTimeout(resolve, milliseconds))
}

/**
 * 使用 Mock handler 执行 API 请求的传输器。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export const mockApiTransport: ApiTransport = {
  async request<TResponse>(request: ApiRequest) {
    const generation = requestGeneration
    await wait(delayMs)
    if (generation !== requestGeneration) {
      throw new ApiError(499, 'MOCK_REQUEST_CANCELLED', 'Mock 请求已因测试边界重置而取消')
    }
    const failure = failures.get(request.path)
    if (failure) {
      failures.delete(request.path)
      throw failure
    }
    const route = handlers.find((item) => item.method === request.method && item.pattern.test(request.path))
    if (!route) throw new ApiError(404, 'NOT_FOUND', `Mock API 未找到：${request.method} ${request.path}`)
    const result = route.handler(request, database)
    const payload = isApiSuccessResponse(result) ? result : createApiSuccessResponse(result)
    return unwrapApiSuccessResponse<TResponse>(payload)
  },
}

export const mockApiControl = {
  /**
   * 让指定路径的下一次请求失败。
   * @param path API 路径
   * @param error 结构化 API 错误
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  failNext(path: string, error: ApiError) {
    failures.set(path, error)
  },
  /**
   * 设置 Mock 请求延时。
   * @param milliseconds 延时毫秒数
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  setDelay(milliseconds: number) {
    delayMs = milliseconds
  },
}

/**
 * 重置 Mock 数据库与请求控制参数。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function resetMockApi() {
  requestGeneration += 1
  database = createMockDatabase()
  delayMs = DEFAULT_DELAY_MS
  failures.clear()
}

export async function downloadMockProjectMaterialBlob(projectId: string, materialId: string): Promise<{ blob: Blob; filename: string }> {
  const material = (database.projectMaterials[projectId] ?? []).find((item) => item.id === materialId)
  if (!material) throw new ApiError(404, 'NOT_FOUND', '资料不存在')
  return buildMockMaterialDownload(material, getMockMaterialFile(materialId))
}
