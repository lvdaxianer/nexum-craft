package com.nexumcraft.platform.prompt.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import java.util.Optional;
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

    private void verifyNoInteractions(PromptVersionRepository repository) {
        org.mockito.Mockito.verifyNoInteractions(repository);
    }
}
