import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { listSkillOptionsRequest } from './template-api'

describe('project template option API', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('loads only skills that are available for template binding', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue([
      {
        id: 'skill-1',
        name: 'system-design',
        description: '',
        tags: '[]',
        originalFilename: 'system-design.zip',
        contentType: 'application/zip',
        fileSize: 1,
        sha256: 'sha',
        version: 1,
        lockVersion: 1,
        reviewStatus: 'APPROVED',
        reviewComment: null,
        reviewedBy: 'admin',
        reviewedAt: null,
        enabled: true,
        publicationStatus: 'PUBLIC',
        current: true,
        resourceLockVersion: 1,
      },
    ] as never)

    const result = await listSkillOptionsRequest()

    expect(get).toHaveBeenCalledWith('/skills/options')
    expect(result).toHaveLength(1)
    expect(result[0]).toMatchObject({ id: 'skill-1', publicationStatus: 'PUBLIC', enabled: true })
  })
})
