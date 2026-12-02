import type { ApiRequest } from '@/api/client'
import type { PageResult } from '@/api/pagination'

const MIN_PAGE = 1
const MIN_PAGE_SIZE = 1
const MAX_PAGE_SIZE = 50

/**
 * 从请求查询参数中读取安全的正整数。
 *
 * @param value 查询参数值
 * @param fallback 无效时的默认值
 * @returns 受边界保护的正整数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function readPositiveInteger(value: string | number | boolean | undefined, fallback: number) {
  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed < MIN_PAGE_SIZE) return fallback
  return parsed
}

/**
 * 对 Mock 数据执行统一分页，保证接口契约包含完整元数据。
 *
 * @param items 待分页数据
 * @param request API 请求
 * @returns 分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function paginate<TItem>(items: TItem[], request: ApiRequest): PageResult<TItem> {
  const page = readPositiveInteger(request.query?.page, MIN_PAGE)
  const requestedPageSize = readPositiveInteger(request.query?.pageSize, MAX_PAGE_SIZE)
  const pageSize = Math.min(requestedPageSize, MAX_PAGE_SIZE)
  const start = (page - MIN_PAGE) * pageSize
  const total = items.length
  return { items: items.slice(start, start + pageSize), page, pageSize, total, totalPages: Math.max(MIN_PAGE, Math.ceil(total / pageSize)) }
}
