package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillUserLibraryEntry;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillUserLibraryRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理当前用户的个人 Skill 集合和公共 Skill 绑定。 */
@Service
public class PersonalSkillLibraryService {
    private final SkillResourceRepository skillRepository;
    private final SkillUserLibraryRepository libraryRepository;
    private final PersonalSkillVersionService versionService;

    /**
     * 创建个人 Skill 库服务。
     *
     * @param skillRepository Skill 资源仓储
     * @param libraryRepository 个人库绑定仓储
     */
    public PersonalSkillLibraryService(
            SkillResourceRepository skillRepository,
            SkillUserLibraryRepository libraryRepository) {
        this(skillRepository, libraryRepository, null);
    }

    @Autowired
    public PersonalSkillLibraryService(
            SkillResourceRepository skillRepository,
            SkillUserLibraryRepository libraryRepository,
            PersonalSkillVersionService versionService) {
        this.skillRepository = skillRepository;
        this.libraryRepository = libraryRepository;
        this.versionService = versionService;
    }

    /** 查询用户拥有和绑定的个人 Skill，按资源 ID 去重。 */
    @Transactional(readOnly = true)
    public List<SkillResource> list(String platformId, UUID userId) {
        LinkedHashMap<UUID, SkillResource> resources = new LinkedHashMap<>();
        addResources(resources, skillRepository.findByPlatformIdAndOwnerIdAndDeletedFalse(
                platformId, userId));
        libraryRepository.findByPlatformIdAndUserIdOrderByCreatedAtDesc(platformId, userId)
                .forEach(entry -> resources.putIfAbsent(
                        entry.getSkillResource().getId(), entry.getSkillResource()));
        return List.copyOf(resources.values());
    }

    /** 将一个可用的公共 Skill 加入当前用户个人库。 */
    @Transactional
    public void add(String platformId, UUID userId, UUID skillId) {
        SkillResource skill = requiredSkill(platformId, skillId);
        if (skill.isPersonal()) {
            if (!userId.equals(skill.getOwnerId())) throw notFound();
            return;
        }
        ensureAvailable(skill);
        if (libraryRepository.findByPlatformIdAndUserIdAndSkillResourceId(
                platformId, userId, skillId).isEmpty()) {
            libraryRepository.save(new SkillUserLibraryEntry(platformId, userId, skill));
            incrementVersion(platformId, userId);
        }
    }

    /** 从当前用户个人库移除一个公共 Skill 绑定。 */
    @Transactional
    public void remove(String platformId, UUID userId, UUID skillId) {
        SkillResource skill = requiredSkill(platformId, skillId);
        if (skill.isPersonal()) {
            if (!userId.equals(skill.getOwnerId())) throw notFound();
            throw new SkillDomainException(SkillErrorCode.INVALID_STATE);
        }
        if (libraryRepository.findByPlatformIdAndUserIdAndSkillResourceId(
                platformId, userId, skillId).isPresent()) {
            libraryRepository.deleteByPlatformIdAndUserIdAndSkillResourceId(
                    platformId, userId, skillId);
            incrementVersion(platformId, userId);
        }
    }

    private void addResources(LinkedHashMap<UUID, SkillResource> resources,
                              List<SkillResource> candidates) {
        if (candidates == null) return;
        candidates.forEach(resource -> resources.putIfAbsent(resource.getId(), resource));
    }

    private SkillResource requiredSkill(String platformId, UUID skillId) {
        return skillRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, skillId)
                .orElseThrow(this::notFound);
    }

    private void ensureAvailable(SkillResource skill) {
        if (!skill.isEnabled() || !skill.isPublic()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_STATE);
        }
    }

    private SkillDomainException notFound() {
        return new SkillDomainException(SkillErrorCode.NOT_FOUND);
    }

    private void incrementVersion(String platformId, UUID userId) {
        if (versionService != null) versionService.increment(platformId, userId);
    }
}
