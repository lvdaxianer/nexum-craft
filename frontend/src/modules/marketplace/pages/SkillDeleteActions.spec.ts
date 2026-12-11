import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessageBox } from 'element-plus'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import * as marketplaceApi from '../api'
import type { SkillResource } from '../skill.types'

/**
 * 构造可删除的 Skill 测试数据。
 *
 * @param overrides - 覆盖默认字段
 * @returns 可用于页面测试的 Skill 资源
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function buildSkill(overrides: Partial<SkillResource> = {}): SkillResource {
  return {
    id: 'skill-delete-1',
    name: '可删除 Skill',
    description: '删除测试',
    tags: [],
    originalFilename: 'skill.zip',
    contentType: 'application/zip',
    fileSize: 128,
    sha256: 'sha256-delete',
    version: 1,
    lockVersion: 3,
    reviewStatus: 'APPROVED',
    reviewComment: null,
    reviewedBy: 'admin',
    reviewedAt: null,
    enabled: false,
    publicationStatus: 'OFFLINE',
    current: true,
    resourceLockVersion: 3,
    ...overrides,
  }
}

describe('Skill delete actions', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('confirms logical deletion and explains that template references remain available', async () => {
    const skill = buildSkill()
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({
      items: [skill], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const remove = vi.spyOn(marketplaceApi, 'deleteSkillResourceRequest').mockResolvedValue(null)
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="skill-delete-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalledWith(
      '删除“可删除 Skill”？删除后会从 Skill 广场隐藏，已绑定场景模板不受影响。',
      '确认删除 Skill？',
      expect.objectContaining({ type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }),
    )
    expect(remove).toHaveBeenCalledWith('skill-delete-1', 3)
    expect(wrapper.find('[data-testid="skill-card-skill-delete-1"]').exists()).toBe(false)
  })
})
