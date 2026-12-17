import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import {
  createSessionTagRequest,
  deleteSessionTagRequest,
  listSessionTagsRequest,
  updateSessionTagRequest,
  type SessionTagInput,
  type SessionTagRecord,
} from '../quick-session-api'

export const useSessionTagStore = defineStore('quick-session-tag', () => {
  const tagState = shallowRef<SessionTagRecord[]>([])
  const tagLoading = shallowRef(false)
  const tagError = shallowRef('')
  const tags = computed(() => tagState.value)

  function reset() {
    tagState.value = []
    tagError.value = ''
  }

  /**
   * 加载标签并保留上一次可用内容。
   * @return 是否加载成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function loadTags(): Promise<boolean> {
    tagLoading.value = true
    tagError.value = ''
    try {
      tagState.value = await listSessionTagsRequest()
      return true
    } catch (error) {
      tagError.value = error instanceof Error ? error.message : '会话标签加载失败，请重试。'
      return false
    } finally {
      tagLoading.value = false
    }
  }

  /**
   * 创建标签并按名称排序。
   * @param input 标签资料
   * @return 新标签
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function createTag(input: SessionTagInput): Promise<SessionTagRecord> {
    const tag = await createSessionTagRequest(input)
    tagState.value = [...tagState.value, tag].sort((left, right) => left.name.localeCompare(right.name))
    return tag
  }

  /**
   * 更新标签并保持列表顺序。
   * @param id 标签标识
   * @param input 标签资料
   * @return 更新后的标签
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function updateTag(id: string, input: SessionTagInput): Promise<SessionTagRecord> {
    const tag = await updateSessionTagRequest(id, input)
    tagState.value = tagState.value.map((item) => item.id === id ? tag : item)
    return tag
  }

  /**
   * 删除标签并清除本地标签状态。
   * @param id 标签标识
   * @return 删除完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function deleteTag(id: string): Promise<void> {
    await deleteSessionTagRequest(id)
    tagState.value = tagState.value.filter((item) => item.id !== id)
  }

  /**
   * 从已加载标签中读取指定标签。
   * @param id 标签标识
   * @return 标签或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function getTagById(id: string): SessionTagRecord | undefined {
    return tagState.value.find((tag) => tag.id === id)
  }

  return { createTag, deleteTag, getTagById, loadTags, reset, tagError, tagLoading, tags, updateTag }
})
