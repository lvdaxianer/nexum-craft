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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
