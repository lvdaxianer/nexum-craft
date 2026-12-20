package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.service.NexumSkillGateway;
import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 协调 Skill 资源、文件物化和 Runtime Global Registry 的一致性。
 *
 * @author lvdaxianer@yeah.net
 */
@Service
public class SkillGlobalReferenceService {
    private final SkillResourceRepository repository;
    private final GlobalSkillSourceProvisioner sourceProvisioner;
    private final NexumSkillGateway gateway;

    public SkillGlobalReferenceService(
            SkillResourceRepository repository,
            GlobalSkillSourceProvisioner sourceProvisioner,
            NexumSkillGateway gateway) {
        this.repository = repository;
        this.sourceProvisioner = sourceProvisioner;
        this.gateway = gateway;
    }

    /**
     * 注册当前版本为 Runtime 全局 Skill。
     *
     * @param platformId 平台标识
     * @param skillId Skill 资源标识
     * @param expectedVersion 逻辑资源乐观锁版本
     * @return 更新后的 Skill 资源
     */
    @Transactional
    public SkillResource reference(String platformId, UUID skillId, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, skillId);
        resource.ensureVersion(expectedVersion);
        if (resource.isGlobalReferenced()) return resource;
        resource.ensureGlobalReferenceAllowed();

        Path source = sourceProvisioner.provision(
                platformId, skillId, resource.getVersion(), resource.getObjectKey());
        register(resource, source);
        resource.referenceGlobal();
        return repository.saveAndFlush(resource);
    }

    /**
     * 注销 Runtime 全局 Skill 引用。
     *
     * @param platformId 平台标识
     * @param skillId Skill 资源标识
     * @param expectedVersion 逻辑资源乐观锁版本
     * @return 更新后的 Skill 资源
     */
    @Transactional
    public SkillResource cancel(String platformId, UUID skillId, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, skillId);
        resource.ensureVersion(expectedVersion);
        cancelIfReferenced(resource);
        return repository.saveAndFlush(resource);
    }

    /**
     * 在资源发生会影响 Runtime 内容的生命周期变更前注销全局引用。
     *
     * @param resource 已加锁的 Skill 资源
     */
    public void cancelIfReferenced(SkillResource resource) {
        if (!resource.isGlobalReferenced()) return;
        try {
            gateway.unregisterGlobal(resource.getName());
        } catch (ProjectException exception) {
            throw runtimeUnavailable();
        }
        resource.clearGlobalReference();
    }

    /**
     * 向 Runtime 注册资源目录，并收敛为 Skill 全局错误码。
     */
    private void register(SkillResource resource, Path source) {
        try {
            gateway.registerGlobal(resource.getName(), source);
        } catch (ProjectException exception) {
            throw runtimeUnavailable();
        }
    }

    /**
     * 创建不暴露 Runtime 内部细节的稳定错误。
     */
    private ProjectException runtimeUnavailable() {
        return new ProjectException(ApiErrorCode.SKILL_GLOBAL_RUNTIME_UNAVAILABLE);
    }

    /**
     * 在平台边界内以悲观锁读取资源。
     */
    private SkillResource findForUpdate(String platformId, UUID skillId) {
        SkillResource resource = repository.findByPlatformIdAndIdForUpdate(platformId, skillId)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        if (resource.isPersonal()) {
            throw new SkillDomainException(SkillErrorCode.NOT_FOUND);
        }
        return resource;
    }
}
