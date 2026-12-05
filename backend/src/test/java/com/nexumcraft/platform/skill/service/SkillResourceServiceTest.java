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
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 验证 Skill 资源服务的同名覆盖和乐观版本门禁。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@ExtendWith(MockitoExtension.class)
class SkillResourceServiceTest {
    @Mock
    private SkillResourceRepository repository;

    private SkillResourceService service;

    /**
     * 准备 Skill 资源服务。
     */
    @BeforeEach
    void setUp() {
        service = new SkillResourceService(repository);
    }

    /**
     * 已启用同名资源不能被新包覆盖。
     */
    @Test
    void shouldRejectReplacementWhenSameNameResourceIsEnabled() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        existing.approve("reviewer");
        existing.enable();
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.createOrReplace("platform-a", draft(" skill ")))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.ENABLED_NAME_CONFLICT));
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 未启用同名资源允许覆盖并清除原审核结果。
     */
    @Test
    void shouldReplaceDisabledResourceAndResetReview() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        existing.approve("reviewer");
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        SkillResource saved = service.createOrReplace("platform-a", draft(" SKILL "));

        assertThat(saved.getVersion()).isEqualTo(2L);
        assertThat(saved.getReviewStatus()).isEqualTo(SkillReviewStatus.PENDING);
        assertThat(saved.isEnabled()).isFalse();
        assertThat(saved.isPublic()).isFalse();
        verify(repository).saveAndFlush(existing);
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

    private SkillResourceDraft draft(String name) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", "skills/package.zip",
                "application/zip", 32L, "sha256");
    }
}
