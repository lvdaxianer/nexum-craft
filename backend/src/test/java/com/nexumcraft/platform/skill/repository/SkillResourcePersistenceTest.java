package com.nexumcraft.platform.skill.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证 Skill 资源的 Flyway schema、平台隔离和规范化名称唯一约束。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@DataJpaTest
@ActiveProfiles("test")
class SkillResourcePersistenceTest {
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private SkillResourceRepository repository;

    @Autowired
    private SkillResourceVersionRepository versionRepository;

    /**
     * 同平台名称唯一、跨平台名称隔离，且资源版本和锁版本可恢复。
     */
    @Test
    void shouldPersistPlatformScopedNormalizedNameAndVersions() {
        SkillResource first = repository.saveAndFlush(
                SkillResource.create("platform-a", draft(" Code Review ")));
        SkillResource otherPlatform = repository.saveAndFlush(
                SkillResource.create("platform-b", draft("code review")));
        entityManager.clear();

        assertThat(repository.findByPlatformIdAndNormalizedNameForUpdate(
                "platform-a", "code review"))
                .get()
                .extracting(SkillResource::getId, SkillResource::getNormalizedName,
                        SkillResource::getVersion, SkillResource::getLockVersion)
                .containsExactly(first.getId(), "code review", 1L, 0L);
        assertThat(repository.findByPlatformIdAndNormalizedNameForUpdate(
                "platform-b", "code review"))
                .get()
                .extracting(SkillResource::getId)
                .isEqualTo(otherPlatform.getId());
    }

    /**
     * 同平台同名资源由数据库约束拒绝重复写入。
     */
    @Test
    void shouldRejectDuplicateNormalizedNameWithinPlatform() {
        repository.saveAndFlush(SkillResource.create("platform-a", draft("Skill")));

        assertThatThrownBy(() -> repository.saveAndFlush(
                SkillResource.create("platform-a", draft(" skill "))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /**
     * 更新资源时数据库乐观锁版本必须递增。
     */
    @Test
    void shouldIncrementLockVersionOnUpdate() {
        SkillResource resource = repository.saveAndFlush(
                SkillResource.create("platform-a", draft("Skill")));
        Long initialVersion = resource.getLockVersion();

        resource.approve("reviewer");
        SkillResource updated = repository.saveAndFlush(resource);

        assertThat(updated.getLockVersion()).isEqualTo(initialVersion + 1L);
    }

    /**
     * 同一逻辑 Skill 的版本文件和审核结果必须独立持久化。
     */
    @Test
    void shouldPersistIndependentImmutableVersions() {
        SkillResource resource = repository.saveAndFlush(
                SkillResource.create("platform-a", draft("Skill")));
        SkillResourceVersion first = versionRepository.saveAndFlush(
                SkillResourceVersion.create(resource, 1L, draft("Skill")));
        SkillResourceVersion second = versionRepository.saveAndFlush(
                SkillResourceVersion.create(resource, 2L,
                        draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2")));
        second.approve("reviewer");
        versionRepository.saveAndFlush(second);
        entityManager.clear();

        assertThat(versionRepository.findBySkillResourceIdAndVersion(resource.getId(), 1L))
                .get()
                .extracting(SkillResourceVersion::getObjectKey,
                        SkillResourceVersion::getSha256, SkillResourceVersion::getReviewStatus)
                .containsExactly("skills/package.zip", "sha256",
                        com.nexumcraft.platform.skill.domain.SkillReviewStatus.PENDING);
        assertThat(versionRepository.findBySkillResourceIdAndVersion(resource.getId(), 2L))
                .get()
                .extracting(SkillResourceVersion::getObjectKey,
                        SkillResourceVersion::getSha256, SkillResourceVersion::getReviewStatus)
                .containsExactly("skills/skill/v2/package.zip", "sha-v2",
                        com.nexumcraft.platform.skill.domain.SkillReviewStatus.APPROVED);
        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    private SkillResourceDraft draft(String name) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", "skills/package.zip",
                "application/zip", 32L, "sha256");
    }

    private SkillResourceDraft draftWithPackage(String name, String objectKey, String sha256) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", objectKey,
                "application/zip", 32L, sha256);
    }
}
