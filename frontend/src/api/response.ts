export const API_SUCCESS_CODE = 'OK'
import { translate } from '@/i18n'
export const API_SUCCESS_MESSAGE = translate('cp.apiSuccess')

export interface ApiSuccessResponse<T> {
  code: string
  message: string
  data: T
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

/**
 * 创建统一成功响应，供 Mock transport 模拟后端 JSON 契约。
 * @param data 业务数据
 * @return 统一成功响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function createApiSuccessResponse<T>(data: T): ApiSuccessResponse<T> {
  return { code: API_SUCCESS_CODE, message: API_SUCCESS_MESSAGE, data }
}

/**
 * 判断未知值是否符合统一成功响应结构。
 * @param value 待判断值
 * @return 是否为统一成功响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function isApiSuccessResponse<T>(value: unknown): value is ApiSuccessResponse<T> {
  return isRecord(value)
    && value.code === API_SUCCESS_CODE
    && typeof value.message === 'string'
    && 'data' in value
}

/**
 * 解包统一成功响应中的业务数据。
 * @param value 后端响应值
 * @return 业务数据
 * @throws Error 当响应缺少统一成功结构时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function unwrapApiSuccessResponse<T>(value: unknown): T {
  if (!isApiSuccessResponse<T>(value)) throw new Error(translate('cp.invalidSuccess'))
  return value.data
}

/**
 * 将未知 JSON 值转换为可读取字段的对象。
 * @param value 未知 JSON 值
 * @return 对象或 null
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function asApiRecord(value: unknown): Record<string, unknown> | null {
  return isRecord(value) ? value : null
}
