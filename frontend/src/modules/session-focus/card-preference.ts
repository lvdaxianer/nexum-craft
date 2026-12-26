import { ref, type Ref } from 'vue'
import { CARD_COLLAPSED_STORAGE_KEY } from './constants'

export { CARD_COLLAPSED_STORAGE_KEY } from './constants'

export interface KeyValueStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

export interface CardPreference {
  cardCollapsed: Ref<boolean>
  setCardCollapsed: (value: boolean) => void
}

/**
 * 创建只持久化小卡片收起状态的偏好实例（不缓存聊天视图或抽屉状态）。
 *
 * @param storage 键值存储适配器
 * @returns 小卡片收起状态引用与更新方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function createCardPreference(storage: KeyValueStorage): CardPreference {
  const cardCollapsed = ref(storage.getItem(CARD_COLLAPSED_STORAGE_KEY) === 'true')

  /**
   * 更新小卡片收起偏好并写入本地存储。
   *
   * @param value 是否收起
   * @author lvdaxianer@yeah.net
   * @date 2026-12-27
   */
  function setCardCollapsed(value: boolean): void {
    cardCollapsed.value = value
    storage.setItem(CARD_COLLAPSED_STORAGE_KEY, value ? 'true' : 'false')
  }

  return { cardCollapsed, setCardCollapsed }
}

let singleton: CardPreference | undefined

/**
 * 返回绑定浏览器 localStorage 的全局共享小卡片偏好单例。
 *
 * @returns 小卡片偏好实例
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function useCardPreference(): CardPreference {
  if (!singleton) singleton = createCardPreference(window.localStorage)
  return singleton
}
