package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.service.NexumSkillGateway;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 验证 Skill 全局引用与 Runtime Registry 的一致性边界。
 *
 * @author lvdaxianer@yeah.net
 */
@ExtendWith(MockitoExtension.class)
class SkillGlobalReferenceServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID SKILL_ID = UUID.randomUUID();
    private static final Path GLOBAL_DIRECTORY = Path.of("/runtime/global/skill");

    @Mock
    private SkillResourceRepository repository;

    @Mock
    private GlobalSkillSourceProvisioner provisioner;

    @Mock
    private NexumSkillGateway gateway;

    private SkillGlobalReferenceService service;

    @BeforeEach
    void setUp() {
        service = new SkillGlobalReferenceService(repository, provisioner, gateway);
    }

    @Test
    void shouldProvisionAndRegisterEligibleSkill() {
        SkillResource resource = approvedEnabledResource();
        when(repository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, SKILL_ID))
                .thenReturn(Optional.of(resource));
        when(provisioner.provision(PLATFORM_ID, SKILL_ID, 1L, resource.getObjectKey()))
                .thenReturn(GLOBAL_DIRECTORY);
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        SkillResource saved = service.reference(PLATFORM_ID, SKILL_ID, 0L);

        assertThat(saved.isGlobalReferenced()).isTrue();
        verify(gateway).registerGlobal(resource.getName(), GLOBAL_DIRECTORY);
        verify(repository).saveAndFlush(resource);
    }

    @Test
    void shouldRejectReferenceWhenSkillIsNotApprovedAndEnabled() {
        SkillResource resource = SkillResource.create(PLATFORM_ID, draft());
        when(repository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, SKILL_ID))
                .thenReturn(Optional.of(resource));

        assertThatThrownBy(() -> service.reference(PLATFORM_ID, SKILL_ID, 0L))
                .isInstanceOf(com.nexumcraft.platform.skill.domain.SkillDomainException.class);

        verify(provisioner, never()).provision(any(), any(), any(Long.class), any());
        verify(gateway, never()).registerGlobal(any(), any());
    }

    @Test
    void shouldBeIdempotentWhenAlreadyReferenced() {
        SkillResource resource = approvedEnabledResource();
        resource.referenceGlobal();
        when(repository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, SKILL_ID))
                .thenReturn(Optional.of(resource));

        assertThat(service.reference(PLATFORM_ID, SKILL_ID, 0L)).isSameAs(resource);

        verify(provisioner, never()).provision(any(), any(), any(Long.class), any());
        verify(gateway, never()).registerGlobal(any(), any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void shouldUnregisterAndClearReference() {
        SkillResource resource = approvedEnabledResource();
        resource.referenceGlobal();
        when(repository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, SKILL_ID))
                .thenReturn(Optional.of(resource));
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.cancel(PLATFORM_ID, SKILL_ID, 0L);

        assertThat(resource.isGlobalReferenced()).isFalse();
        verify(gateway).unregisterGlobal(resource.getName());
        verify(repository).saveAndFlush(resource);
    }

    @Test
    void shouldKeepReferenceWhenRuntimeUnregisterFails() {
        SkillResource resource = approvedEnabledResource();
        resource.referenceGlobal();
        when(repository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, SKILL_ID))
                .thenReturn(Optional.of(resource));
        whenRuntimeUnavailable();

        assertThatThrownBy(() -> service.cancel(PLATFORM_ID, SKILL_ID, 0L))
                .isInstanceOf(ProjectException.class)
                .satisfies(error -> assertThat(((ProjectException) error).getErrorCode())
                        .isEqualTo(ApiErrorCode.SKILL_GLOBAL_RUNTIME_UNAVAILABLE));

        assertThat(resource.isGlobalReferenced()).isTrue();
        verify(repository, never()).saveAndFlush(any());
    }

    private void whenRuntimeUnavailable() {
        org.mockito.Mockito.doThrow(new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(gateway).unregisterGlobal(any());
    }

    private SkillResource approvedEnabledResource() {
        SkillResource resource = SkillResource.create(PLATFORM_ID, draft());
        ReflectionTestUtils.setField(resource, "id", SKILL_ID);
        resource.approve("reviewer");
        resource.enable();
        return resource;
    }

    private SkillResourceDraft draft() {
        return new SkillResourceDraft(
                "system-design", "description", "[]", "skill.zip",
                "skills/system-design/v1/package.zip", "application/zip", 10L, "sha256");
    }
}
