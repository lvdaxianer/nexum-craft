export const DEFAULT_PAGE = 1
export const DEFAULT_PAGE_SIZE = 3

export interface PageResult<TItem> {
  items: TItem[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

/**
 * 创建带有完整分页元数据的本地页面结果。
 *
 * @param items 当前页面数据
 * @param page 当前页码
 * @param pageSize 当前页大小
 * @returns 分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createPageResult<TItem>(items: TItem[], page = DEFAULT_PAGE, pageSize = DEFAULT_PAGE_SIZE): PageResult<TItem> {
  const total = items.length
  return { items, page, pageSize, total, totalPages: Math.max(DEFAULT_PAGE, Math.ceil(total / pageSize)) }
}

/**
 * 按稳定标识合并列表，只替换实际发生变化的行。
 *
 * @param current 当前列表
 * @param incoming 新页面数据
 * @returns 保留旧引用的合并列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function mergePageItems<TItem extends { id: string }>(current: TItem[], incoming: TItem[]): TItem[] {
  const currentById = new Map(current.map((item) => [item.id, item]))
  return incoming.map((item) => {
    const previous = currentById.get(item.id)
    if (!previous) return item
    const isUnchanged = Object.keys(item).every((key) => previous[key as keyof TItem] === item[key as keyof TItem])
    return isUnchanged ? previous : item
  })
}
