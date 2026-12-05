package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 验证 Skill 资源服务的版本隔离和乐观版本门禁。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@ExtendWith(MockitoExtension.class)
class SkillResourceServiceTest {
    @Mock
    private SkillResourceRepository repository;

    @Mock
    private SkillResourceVersionRepository versionRepository;

    private SkillResourceService service;

    /**
     * 准备 Skill 资源服务。
     */
    @BeforeEach
    void setUp() {
        service = new SkillResourceService(repository, null, null, versionRepository);
    }

    /**
     * 过期版本不能审核当前资源。
     */
    @Test
    void shouldRejectStaleVersionBeforeApproval() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", 7L))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.approve("platform-a", 7L, 99L, "reviewer"))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.VERSION_CONFLICT));
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 待审核版本不能切换为当前版本。
     */
    @Test
    void shouldRejectPendingVersionAsCurrent() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(resource, "id", 7L);
        SkillResourceVersion pending = SkillResourceVersion.create(
                resource, 2L, draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", 7L))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(7L, 2L))
                .thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.setCurrentVersion("platform-a", 7L, 2L, 0L))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.REVIEW_REQUIRED));
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 审核后显式切换版本，且保留逻辑 Skill 原有启用状态。
     */
    @Test
    void shouldApproveAndSwitchVersionWithoutMutatingVersionMetadata() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(resource, "id", 7L);
        resource.approve("reviewer");
        resource.enable();
        SkillResourceVersion second = SkillResourceVersion.create(
                resource, 2L, draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", 7L))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(7L, 2L))
                .thenReturn(Optional.of(second));
        when(versionRepository.saveAndFlush(second)).thenReturn(second);
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.approveVersion("platform-a", 7L, 2L, 0L, "reviewer");
        service.setCurrentVersion("platform-a", 7L, 2L, 0L);

        assertThat(second.getVersion()).isEqualTo(2L);
        assertThat(second.getObjectKey()).isEqualTo("skills/skill/v2/package.zip");
        assertThat(second.getReviewStatus()).isEqualTo(SkillReviewStatus.APPROVED);
        assertThat(resource.getVersion()).isEqualTo(2L);
        assertThat(resource.getObjectKey()).isEqualTo("skills/skill/v2/package.zip");
        assertThat(resource.isEnabled()).isTrue();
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
