import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessage, ElMessageBox } from 'element-plus'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import * as marketplaceApi from '../api'
import type { SkillResource } from '../skill.types'
import * as notifyModule from '@/utils/notify'

function buildSkill(overrides: Partial<SkillResource> = {}): SkillResource {
  return {
    id: 'skill-global-action',
    name: '全局助手',
    description: 'global reference test',
    tags: [],
    originalFilename: 'skill.zip',
    contentType: 'application/zip',
    fileSize: 128,
    sha256: 'sha256-global',
    version: 1,
    lockVersion: 3,
    reviewStatus: 'APPROVED',
    reviewComment: null,
    reviewedBy: 'admin',
    reviewedAt: null,
    enabled: true,
    publicationStatus: 'OFFLINE',
    current: true,
    resourceLockVersion: 3,
    globalReferenced: false,
    ...overrides,
  }
}

describe('Skill global actions', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('confirms global reference and updates the card status', async () => {
    const skill = buildSkill()
    const referenced = buildSkill({ globalReferenced: true })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({
      items: [skill], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const reference = vi.spyOn(marketplaceApi, 'referenceGlobalSkillResourceRequest').mockResolvedValue(referenced)
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="skill-toggle-global-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalledWith(
      '引用后，Runtime 会把该 Skill 注册为全局能力；发布状态不影响此次引用。',
      '确认引用全局 Skill？',
      expect.objectContaining({ confirmButtonText: '确认引用', cancelButtonText: '取消' }),
    )
    expect(reference).toHaveBeenCalledWith('skill-global-action', { version: 3 })
    expect(wrapper.get('[data-testid="skill-toggle-global-button"]').text()).toContain('取消全局')
  })

  it('confirms cancellation and reports Runtime failures safely', async () => {
    const skill = buildSkill({ globalReferenced: true })
    vi.spyOn(marketplaceApi, 'listSkillResourcesRequest').mockResolvedValue({
      items: [skill], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const cancel = vi.spyOn(marketplaceApi, 'cancelGlobalSkillResourceRequest')
      .mockRejectedValue(new Error('Runtime 全局 Skill 操作不可用'))
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const error = vi.spyOn(notifyModule, 'notifyError').mockImplementation(() => undefined as never)
    const wrapper = mount(SkillMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="skill-toggle-global-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalledWith(
      '取消后，Runtime 不再把该 Skill 作为全局能力提供。',
      '确认取消全局引用？',
      expect.objectContaining({ confirmButtonText: '确认取消', cancelButtonText: '取消' }),
    )
    expect(cancel).toHaveBeenCalledWith('skill-global-action', 3)
    expect(error).toHaveBeenCalledWith('Runtime 全局 Skill 操作不可用')
  })
})
