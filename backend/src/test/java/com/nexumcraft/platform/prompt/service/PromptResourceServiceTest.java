package com.nexumcraft.platform.prompt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.prompt.web.PromptResponse;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 验证 Prompt 逻辑删除的租户、状态与乐观锁边界。 */
@ExtendWith(MockitoExtension.class)
class PromptResourceServiceTest {
    @Mock
    private PromptResourceRepository repository;

    @Mock
    private PromptVersionRepository versionRepository;

    private PromptResourceService service;

    @BeforeEach
    void setUp() {
        service = new PromptResourceService(repository, versionRepository, new ObjectMapper());
    }

    @Test
    void shouldRejectDeleteWhenLockVersionIsStale() {
        PromptResource prompt = PromptResource.create("platform-a", "架构设计", "描述", "[]");
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(prompt));

        assertThatThrownBy(() -> service.delete("platform-a", TestIds.id(7L), 99L))
                .isInstanceOf(PromptDomainException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(
                        ((PromptDomainException) error).getErrorCode())
                        .isEqualTo(ApiErrorCode.CONFLICT));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void shouldBatchCurrentVersionsAndReturnBoundedPromptCards() {
        PromptResource first = org.mockito.Mockito.mock(PromptResource.class);
        PromptResource second = org.mockito.Mockito.mock(PromptResource.class);
        PromptVersion firstVersion = org.mockito.Mockito.mock(PromptVersion.class);
        when(first.getId()).thenReturn(TestIds.id(101L));
        when(first.getName()).thenReturn("架构 Prompt");
        when(first.getDescription()).thenReturn("描述");
        when(first.getTagsJson()).thenReturn("[\"设计\"]");
        when(first.getCurrentVersion()).thenReturn(2);
        when(first.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(first.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(first.getLockVersion()).thenReturn(1L);
        when(second.getId()).thenReturn(TestIds.id(102L));
        when(second.getName()).thenReturn("测试 Prompt");
        when(second.getDescription()).thenReturn("");
        when(second.getTagsJson()).thenReturn("[]");
        when(second.getCurrentVersion()).thenReturn(1);
        when(second.getReviewStatus()).thenReturn(SkillReviewStatus.PENDING);
        when(second.getPublicationStatus()).thenReturn(SkillPublicationStatus.OFFLINE);
        when(second.getLockVersion()).thenReturn(0L);
        when(firstVersion.getPromptId()).thenReturn(TestIds.id(101L));
        when(firstVersion.getContent()).thenReturn("内容".repeat(200));
        when(repository.search(eq("platform-a"), eq(null), eq(""), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 20), 2));
        when(versionRepository.findByPromptIdIn(List.of(TestIds.id(101L), TestIds.id(102L))))
                .thenReturn(List.of(firstVersion));

        var result = service.list("platform-a", null, null, 1, 20);

        assertThat(result.items()).hasSize(2);
        assertThat(result.items().get(0).preview()).hasSize(241);
        assertThat(result.items().get(0)).extracting("version").isEqualTo(2);
        verify(versionRepository).findByPromptIdIn(List.of(TestIds.id(101L), TestIds.id(102L)));
        verify(versionRepository, never()).findByPromptIdAndVersion(any(), any(Integer.class));
    }

    @Test
    void shouldNotReadPromptVersionsForAnEmptyPage() {
        when(repository.search(eq("platform-a"), eq(null), eq(""), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        var result = service.list("platform-a", null, null, 1, 20);

        assertThat(result.items()).isEmpty();
        verifyNoInteractions(versionRepository);
    }

    @Test
    void shouldBatchPromptVersionsForPromptOptions() {
        PromptResource first = org.mockito.Mockito.mock(PromptResource.class);
        PromptResource second = org.mockito.Mockito.mock(PromptResource.class);
        PromptVersion firstVersion = org.mockito.Mockito.mock(PromptVersion.class);
        PromptVersion secondVersion = org.mockito.Mockito.mock(PromptVersion.class);
        when(first.getId()).thenReturn(TestIds.id(111L));
        when(first.getTagsJson()).thenReturn("[]");
        when(first.getCurrentVersion()).thenReturn(2);
        when(second.getId()).thenReturn(TestIds.id(112L));
        when(second.getTagsJson()).thenReturn("[]");
        when(second.getCurrentVersion()).thenReturn(1);
        when(firstVersion.getPromptId()).thenReturn(TestIds.id(111L));
        when(firstVersion.getContent()).thenReturn("第一份内容");
        when(secondVersion.getPromptId()).thenReturn(TestIds.id(112L));
        when(secondVersion.getContent()).thenReturn("第二份内容");
        when(repository.findByPlatformIdAndReviewStatusAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                "platform-a", SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC))
                .thenReturn(List.of(first, second));
        when(versionRepository.findByPromptIdIn(List.of(TestIds.id(111L), TestIds.id(112L))))
                .thenReturn(List.of(firstVersion, secondVersion));

        var result = service.listOptions("platform-a");

        assertThat(result).hasSize(2);
        assertThat(result).extracting(PromptResponse::content)
                .containsExactly("第一份内容", "第二份内容");
        verify(versionRepository).findByPromptIdIn(List.of(TestIds.id(111L), TestIds.id(112L)));
        verify(versionRepository, never()).findByPromptIdAndVersion(any(), any(Integer.class));
    }

    @Test
    void shouldLogicalDeletePromptAndKeepVersionRepositoryUntouched() {
        PromptResource prompt = PromptResource.create("platform-a", "架构设计", "描述", "[]");
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(prompt));
        when(repository.saveAndFlush(prompt)).thenReturn(prompt);

        service.delete("platform-a", TestIds.id(7L), 0L);

        verify(repository).saveAndFlush(prompt);
        verifyNoInteractions(versionRepository);
    }

    @Test
    void shouldListPromptVersionsDescendingAndMarkCurrentVersion() {
        PromptResource prompt = org.mockito.Mockito.mock(PromptResource.class);
        PromptVersion older = org.mockito.Mockito.mock(PromptVersion.class);
        PromptVersion current = org.mockito.Mockito.mock(PromptVersion.class);
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(prompt));
        when(prompt.getId()).thenReturn(TestIds.id(7L));
        when(prompt.getCurrentVersion()).thenReturn(2);
        when(older.getId()).thenReturn(TestIds.id(71L));
        when(older.getVersion()).thenReturn(1);
        when(older.getCreatedAt()).thenReturn(Instant.parse("2026-12-10T10:00:00Z"));
        when(current.getId()).thenReturn(TestIds.id(72L));
        when(current.getVersion()).thenReturn(2);
        when(current.getCreatedAt()).thenReturn(Instant.parse("2026-12-11T10:00:00Z"));
        when(versionRepository.findByPromptIdOrderByVersionDesc(eq(TestIds.id(7L)), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(current, older), PageRequest.of(0, 20), 2));

        var result = service.listVersions("platform-a", TestIds.id(7L), 1, 20);

        assertThat(result.items()).extracting(item -> item.version()).containsExactly(2, 1);
        assertThat(result.items().get(0).current()).isTrue();
        assertThat(result.items().get(1).current()).isFalse();
    }

    @Test
    void shouldHideVersionHistoryWhenPromptIsNotVisibleInPlatform() {
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-b", TestIds.id(7L)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listVersions("platform-b", TestIds.id(7L), 1, 20))
                .isInstanceOf(PromptDomainException.class)
                .satisfies(error -> assertThat(((PromptDomainException) error).getErrorCode())
                        .isEqualTo(ApiErrorCode.PROMPT_NOT_FOUND));
        verifyNoInteractions(versionRepository);
    }

    @Test
    void shouldReadPromptVersionDetailWithoutMutation() {
        PromptResource prompt = org.mockito.Mockito.mock(PromptResource.class);
        PromptVersion version = org.mockito.Mockito.mock(PromptVersion.class);
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(prompt));
        when(prompt.getId()).thenReturn(TestIds.id(7L));
        when(prompt.getCurrentVersion()).thenReturn(1);
        when(versionRepository.findByPromptIdAndVersion(TestIds.id(7L), 1))
                .thenReturn(Optional.of(version));
        when(version.getId()).thenReturn(TestIds.id(71L));
        when(version.getVersion()).thenReturn(1);
        when(version.getContent()).thenReturn("你是一名架构师");
        when(version.getCreatedAt()).thenReturn(Instant.parse("2026-12-10T10:00:00Z"));

        var result = service.getVersion("platform-a", TestIds.id(7L), 1);

        assertThat(result.content()).isEqualTo("你是一名架构师");
        assertThat(result.current()).isTrue();
        verify(versionRepository).findByPromptIdAndVersion(TestIds.id(7L), 1);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectMissingPromptVersion() {
        PromptResource prompt = org.mockito.Mockito.mock(PromptResource.class);
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(prompt));
        when(prompt.getId()).thenReturn(TestIds.id(7L));
        when(versionRepository.findByPromptIdAndVersion(TestIds.id(7L), 9))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getVersion("platform-a", TestIds.id(7L), 9))
                .isInstanceOf(PromptDomainException.class)
                .satisfies(error -> assertThat(((PromptDomainException) error).getErrorCode())
                        .isEqualTo(ApiErrorCode.PROMPT_NOT_FOUND));
    }

    private void verifyNoInteractions(PromptVersionRepository repository) {
        org.mockito.Mockito.verifyNoInteractions(repository);
    }
}
