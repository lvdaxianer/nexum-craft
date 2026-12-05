package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillName;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;

/**
 * Skill 资源领域服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillResourceService {
    private final SkillResourceRepository repository;

    /**
     * 创建 Skill 资源领域服务。
     *
     * @param repository Skill 资源持久化端口
     */
    public SkillResourceService(SkillResourceRepository repository) {
        this.repository = repository;
    }

    /**
     * 创建资源或替换同名未启用资源。
     *
     * @param platformId 平台标识
     * @param draft 包和元数据
     * @return 保存后的资源
     */
    public SkillResource createOrReplace(String platformId, SkillResourceDraft draft) {
        String normalizedName = new SkillName(draft.name()).normalized();
        return repository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName)
                .map(existing -> replace(existing, draft))
                .orElseGet(() -> repository.saveAndFlush(SkillResource.create(platformId, draft)));
    }

    /**
     * 审核通过资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @param reviewer 审核人
     * @return 保存后的资源
     */
    public SkillResource approve(String platformId, Long id, long expectedVersion, String reviewer) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.approve(reviewer);
        return repository.saveAndFlush(resource);
    }

    /**
     * 启用资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    public SkillResource enable(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.enable();
        return repository.saveAndFlush(resource);
    }

    /**
     * 发布资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    public SkillResource publish(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.publish();
        return repository.saveAndFlush(resource);
    }

    /**
     * 停用资源并自动下架。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    public SkillResource disable(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.disable();
        return repository.saveAndFlush(resource);
    }

    /**
     * 删除已停用且已下架的资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     */
    public void delete(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.ensureDeletable();
        repository.delete(resource);
    }

    private SkillResource replace(SkillResource existing, SkillResourceDraft draft) {
        existing.replace(draft);
        return repository.saveAndFlush(existing);
    }

    private SkillResource findForUpdate(String platformId, Long id) {
        return repository.findByPlatformIdAndIdForUpdate(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
    }
}
