import {
  CARD_DEFAULT_OFFSET_PX,
  CARD_POSITION_STORAGE_KEY,
  CARD_VIEWPORT_MARGIN_PX,
} from './constants'

export interface DockPosition {
  x: number
  y: number
}

export interface DockPositionStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
  removeItem(key: string): void
}

/**
 * 将卡片左上角坐标限制在视口可见范围内，避免拖出屏幕后无法找回。
 *
 * @param position 目标左上角坐标
 * @param cardWidth 卡片宽度像素值
 * @param cardHeight 卡片高度像素值
 * @param viewportWidth 视口宽度像素值
 * @param viewportHeight 视口高度像素值
 * @returns 限制后的合法坐标
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function clampDockPosition(
  position: DockPosition,
  cardWidth: number,
  cardHeight: number,
  viewportWidth: number,
  viewportHeight: number,
): DockPosition {
  const maxX = Math.max(CARD_VIEWPORT_MARGIN_PX, viewportWidth - cardWidth - CARD_VIEWPORT_MARGIN_PX)
  const maxY = Math.max(CARD_VIEWPORT_MARGIN_PX, viewportHeight - cardHeight - CARD_VIEWPORT_MARGIN_PX)
  return {
    x: Math.min(Math.max(position.x, CARD_VIEWPORT_MARGIN_PX), maxX),
    y: Math.min(Math.max(position.y, CARD_VIEWPORT_MARGIN_PX), maxY),
  }
}

/**
 * 从本地存储读取上次保存的卡片坐标，损坏或缺失数据返回 undefined 走默认右下角定位。
 *
 * @param storage 本地存储适配器
 * @returns 合法坐标或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function readStoredDockPosition(storage: DockPositionStorage): DockPosition | undefined {
  try {
    const raw = storage.getItem(CARD_POSITION_STORAGE_KEY)
    if (!raw) return undefined
    const parsed: unknown = JSON.parse(raw)
    if (typeof parsed !== 'object' || parsed === null) return undefined
    const candidate = parsed as { x?: unknown; y?: unknown }
    // 坐标必须是有限数值，拒绝字符串、NaN 与 Infinity
    if (typeof candidate.x !== 'number' || !Number.isFinite(candidate.x)) return undefined
    if (typeof candidate.y !== 'number' || !Number.isFinite(candidate.y)) return undefined
    return { x: candidate.x, y: candidate.y }
  } catch {
    return undefined
  }
}

/**
 * 持久化卡片左上角坐标到本地存储，存储不可用时静默降级为仅当前会话生效。
 *
 * @param storage 本地存储适配器
 * @param position 待保存坐标
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function writeStoredDockPosition(storage: DockPositionStorage, position: DockPosition): void {
  try {
    storage.setItem(CARD_POSITION_STORAGE_KEY, JSON.stringify({ x: position.x, y: position.y }))
  } catch {
    // 隐私模式或配额满时仅保留内存坐标，不阻断拖拽交互
  }
}

/**
 * 清除本地存储中的自定义坐标，下次渲染回到默认右下角偏移位置。
 *
 * @param storage 本地存储适配器
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function clearStoredDockPosition(storage: DockPositionStorage): void {
  try {
    storage.removeItem(CARD_POSITION_STORAGE_KEY)
  } catch {
    // 存储不可用无需额外处理
  }
}

/**
 * 计算未自定义位置时的默认右下角左上角坐标（right/bottom 各 16px）。
 *
 * @param cardWidth 卡片宽度像素值
 * @param cardHeight 卡片高度像素值
 * @param viewportWidth 视口宽度像素值
 * @param viewportHeight 视口高度像素值
 * @returns 默认左上角坐标
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function defaultDockPosition(
  cardWidth: number,
  cardHeight: number,
  viewportWidth: number,
  viewportHeight: number,
): DockPosition {
  return clampDockPosition(
    {
      x: viewportWidth - cardWidth - CARD_DEFAULT_OFFSET_PX,
      y: viewportHeight - cardHeight - CARD_DEFAULT_OFFSET_PX,
    },
    cardWidth,
    cardHeight,
    viewportWidth,
    viewportHeight,
  )
}
